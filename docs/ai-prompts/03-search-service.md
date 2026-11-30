# Prompt 03: search-service

Read CLAUDE.md first (mandatory STYLE RULES) and review ingestion-service (Flyway schema of
`itinerary`, indexes, format of the ingestion report stored in `ingestion_run`).

Create the `search-service` module (Spring Boot, port 8082) and enable it in the root pom.
Its own read model (do NOT reuse classes from ingestion-service: no shared domain).

Packages `com.esuena.search.{domain,application,infrastructure,api}`:
- domain (pure Java): `SearchCriteria` (origin, destination, maxPrice, carrier, limit with max 200),
  `PageCursor` (lastFinalPrice + lastId), `ItinerarySummary`, `SearchPage` (items + nextCursor),
  `ProviderStatusSnapshot`; ports `ItinerarySearchRepository`, `SearchCache`.
- application: `SearchItinerariesUseCase` (cache-aside: look in the cache; if missing, the DB; store
  in the cache), `IngestionNotificationService` (receives reports, bumps the cache version, keeps the
  last provider status and notifies the SSE subscribers).
- infrastructure:
  - `JdbcItinerarySearchRepository` with KEYSET pagination:
    `WHERE (final_price, id) > (:lastPrice, :lastId) ... ORDER BY final_price, id LIMIT :limit + 1`
    (ask for one extra to know whether there is a next page). Optional filters built in a readable
    way and ALWAYS with parameters (no value concatenation). A short comment explaining why keyset
    and not offset with 1M rows (O(offset) cost vs index, stability with new data).
  - Opaque cursor: URL-safe Base64 of `price|id`, with validation (400 if invalid).
  - Postgres connection configured by env. No Flyway in this service.
  - `RedisSearchCache`: key = `search:v{version}:{hash of criteria+cursor}`, 60 s TTL (justify it),
    version in the `search:version` key, incremented with every new ingestion report. If Redis fails
    (exception / short timeout), log it and go straight to Postgres: search never fails because of Redis.
  - `JdbcIngestionEventPoller`: polls the `ingestion_run` table every second with a named thread
    ("anything newer than the last id I saw?"). It must not bring down startup if the table is not
    there yet.
- api:
  - `GET /api/itineraries?origin=&destination=&maxPrice=&carrier=&limit=&cursor=` →
    `{ items: [...], nextCursor: "..." | null, count }`.
  - `GET /api/providers/status` → last known provider and ingestion status.
  - `GET /api/events` (SSE, `text/event-stream`): `ingestion-completed` event with the summary and
    provider status, and a `heartbeat` every ~15 s so proxies do not cut the connection.
    `X-Accel-Buffering: no` header.
  - Actuator health.

Tests (all with `mvn -q -B verify`):
- Unit: cursor encoding/decoding, criteria validation.
- Testcontainers integration (Postgres 16): create the schema (copy the migration SQL into a test
  script of the module itself), insert ~500 rows, walk all the pages with keyset and check there are
  no repeats or gaps and that the order is stable; and filters.
- A test that if Redis is not available, search keeps working.
- ArchUnit for domain.

Multi-stage Dockerfile `search-service/Dockerfile` (same pattern). Follow the STYLE RULES of
CLAUDE.md to the letter. `mvn -q -B verify` from the root must pass. Do not git commit.
End with a short summary.
