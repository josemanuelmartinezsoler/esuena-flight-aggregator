# Prompt 02: ingestion-service

Read CLAUDE.md first (context, architecture and mandatory STYLE RULES) and review what already
exists (root pom, mock-providers: the exact endpoints and formats they return).

Create the `ingestion-service` module (Spring Boot, port 8081) and enable it in the root pom.

Packages `com.esuena.ingestion.{domain,application,infrastructure,api}`:
- domain (pure Java, no Spring/Jackson/JDBC/Redis):
  - Value objects / records: `Itinerary`, `FlightSegment`, `Money` (BigDecimal + currency), `AirportCode`,
    `CarrierCode`, `DedupKey`, `ProviderName`, `ProviderFetchResult` (OK / FAILED / TIMEOUT /
    CIRCUIT_OPEN + number of itineraries + duration).
  - `ItineraryValidator` (or separate rules): drops dead legs (a segment's arrival ≠ the next one's
    departure), invalid connections (connection < 30 min, negative or > 24 h) and empty itineraries.
  - `DedupKey` = SHA-256 hash of airline + flight numbers + connection airports + departure times.
  - `ItineraryDeduplicator`: keeps the cheapest per DedupKey.
  - `MarkupPolicy`: applies the OTA markup (default 5%, configurable) → final price rounded to 2 decimals.
  - Ports (interfaces): `FlightProviderClient`, `ItineraryRepository`, `IngestionEventPublisher`.
- application:
  - `RunIngestionUseCase`: calls the 3 providers IN PARALLEL using a virtual-thread executor,
    waits for all of them, gathers those that answer (partial results if one fails), validates,
    deduplicates, applies markup, saves in batches and publishes the `IngestionCompleted` event with
    the status of each provider. Returns an `IngestionReport`. Prevents overlapping ingestions
    (simple lock).
- infrastructure:
  - HTTP clients per provider (RestClient or java.net.http.HttpClient) + parsers:
    Jackson for Alpha (JSON), StAX for Beta (XML), line-by-line streaming reading for Gamma (CSV).
    Each parser translates into the domain model (anti-corruption layer).
  - `ResilientFlightProviderClient` decorator with Resilience4j PER PROVIDER: TimeLimiter ~3 s,
    Retry (2 retries, exponential backoff with jitter) ONLY for HTTP 500, CircuitBreaker
    (sliding window, 50% threshold). Configurable in application.yml.
    Justify each number with a comment.
  - `JdbcItineraryRepository`: batch upsert with
    `INSERT ... ON CONFLICT (dedup_key) DO UPDATE SET ... WHERE excluded.base_price < itinerary.base_price`
    (adapt column names; comment why ON CONFLICT is atomic and safe under concurrency).
  - Flyway `V1__create_itinerary.sql`: `itinerary` table (id bigserial, dedup_key unique, provider,
    carrier, flight_numbers, origin, destination, departure_time, arrival_time, stops, segments jsonb,
    base_price, final_price, currency, updated_at) + composite indexes designed for search
    (`(origin, destination, final_price, id)`, `(carrier, final_price, id)`, `(final_price, id)`).
    `V2__create_ingestion_run.sql`: `ingestion_run` table (id bigserial, ingestion_id, finished_at,
    report jsonb) where each ingestion's report is stored.
  - `JdbcIngestionEventPublisher`: INSERT of the report JSON into `ingestion_run` and trimming to the
    latest 1000. If it fails, log and do not break the ingestion.
  - Configurable `@Scheduled` (default every 5 min, and one at startup after a few seconds).
- api: `POST /api/ingestions` (synchronous: waits and returns the IngestionReport; 409 if one is
  already running), `GET /api/ingestions/latest`. Actuator health.

Tests (all must pass with `mvn -q -B verify`):
- Domain unit tests: dedup (cheapest wins), 5% markup and rounding, dead legs, invalid connections,
  DedupKey stability.
- Unit tests of the 3 parsers with real samples of the mock-providers format.
- Integration with Testcontainers (Postgres 16): the upsert only lowers the price, never raises it.
- Integration with WireMock: one provider with latency > timeout and another returning 500 → the
  ingestion ends with partial results and correct TIMEOUT/FAILED statuses.
- ArchUnit: the domain package does not depend on Spring, Jackson, java.sql, Redis or infrastructure.

Multi-stage Dockerfile in `ingestion-service/Dockerfile` (context = repo root, same pattern as
mock-providers). Config by env: DB URL/user/password, provider URLs, markup, schedule.

Follow the STYLE RULES of CLAUDE.md to the letter. Docker is available for Testcontainers. Run
`mvn -q -B verify` from the root and fix until it passes. Do not git commit.
End with a short summary.
