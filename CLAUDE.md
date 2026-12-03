# CLAUDE.md: rules of the E-sueña project (eDreams take-home)

Claude CLI reads this file in every session. It holds the project context and the MANDATORY style
rules. If a one-off instruction contradicts this file, this file wins as far as code style goes.

## 1. Context
Technical assessment for eDreams ODIGEO: "Flight Aggregation & Cache Optimization System".
An OTA that ingests, processes, deduplicates and shows itineraries from 3 simulated GDS:
- Mock-Alpha: returns raw JSON lists.
- Mock-Beta: returns deeply nested XML.
- Mock-Gamma: returns a stream of comma-separated text (CSV).

Functional requirements:
- Concurrent multi-provider ingestion (all 3 at once).
- Dedup: identical itinerary = same airline, flight numbers, connections and departure times.
  Keep the cheapest final price, apply an OTA markup per provider (5% each by default, configurable).
  Filter out dead legs and invalid connections.
- Volume: 100,000 - 1,000,000 combinations per day.
- Search API: filters origin, destination, maxPrice, carrier; keyset pagination (justified).
- Real-time frontend dashboard.

Technical constraints:
- Clean Architecture / DDD: the domain isolated from frameworks, network clients and the database.
- Resilience: providers with 100-5000 ms latency and occasional 500 errors; the aggregation neither
  blocks nor fails as a whole if a provider drops (partial results).
- Everything starts with `docker compose up --build`.

## 2. Approved architecture (do not change without asking)
- Java 21, Spring Boot 3.x, Maven multi-module. Minimal `common` module, NO shared domain.
- Services: `mock-providers`, `ingestion-service`, `search-service`, `frontend` (React+TS+Vite, nginx).
- Each Java service with packages `domain` / `application` / `infrastructure` / `api`.
  `domain` is pure Java: it imports no Spring, Jackson, JDBC, Redis or anything network-related.
- ingestion-service: the only writer to Postgres. Virtual threads to call the 3 providers in
  parallel. Resilience4j per provider (TimeLimiter ~3 s, Retry with backoff only for 500,
  CircuitBreaker). Parsers: Jackson (JSON), StAX (XML), streaming CSV.
  Upsert `ON CONFLICT (dedup_key) DO UPDATE ... WHERE excluded.final_price < itinerary.final_price`.
  A markup change reprices that provider's stored rows at startup (`applied_markup`).
  Triggered by @Scheduled and `POST /api/ingestions`. Saves the `IngestionCompleted` report, with
  the status of each provider, in the `ingestion_run` table of Postgres. Migrations with Flyway.
- search-service: read-only. Keyset by (final_price, id), opaque Base64 cursor, nextCursor, limit.
  Redis cache with TTL and a key version that increases with every ingestion report; if Redis
  fails, it goes straight to Postgres. SSE with ingestion notices and provider status.
- Communication: synchronous REST (frontend→search, ingestion→mocks) + the `ingestion_run` table
  that search polls every second (ingestion→search).
- Shared Postgres 16 (ingestion writes, search reads: light CQRS) + Redis.

## 3. STYLE RULES (MANDATORY IN ALL CODE: Java, TypeScript, tests, mocks)
The author (Jose) must be able to read and defend every line live in front of eDreams.
1. **Human-readable, not "clever".** Avoid lambdas and chained streams
   (`.stream().filter().map().collect()`), nested ternaries and cryptic one-liners.
   Use plain `for` loops and named private methods that say what they do.
   Reasonable exception: when an API requires a callback (for example `Callable` for Resilience4j,
   `useEffect` in React), prefer a class or a named method reference, and if there is no other way
   a one-line lambda that only calls a named method.
2. **Very clear, descriptive names** for variables, methods and classes
   (`cheapestItineraryByDedupKey`, not `m`; `fetchFlightsFromProvider`, not `go`).
3. **Few comments, in English, only the key ones.** One comment per non-obvious decision (why
   keyset, why ON CONFLICT, why that timeout or TTL). No comments that repeat the code.
4. **Important decisions are justified** (one or two lines): keyset vs offset, ON CONFLICT, each
   timeout / retry / circuit breaker and its numbers, virtual threads, table vs Kafka, TTL.
5. **Good organization beats brevity.** Small classes with a single responsibility, coherent
   packages, short methods. Better more clear files than few dense ones.
6. Comments and Javadoc in English (brief); code identifiers in English. Everything in the repo
   (docs, scripts, messages) is in English.
7. No real secrets in the repo: development credentials only, through environment variables
   with obvious defaults (for example `esuena_dev_password`).
8. Tests named so they read like sentences (`keepsTheCheapestItineraryWhenTwoProvidersReturnTheSameFlight`)
   and with a commented given / when / then structure.

## 4. Working conventions
- Do not use folders called build, dist, out, target for anything that must be kept (the Maven/Vite
  output folders are fine and go in .gitignore).
- After Java changes: `mvn -q -B verify` from the root must pass.
- After frontend changes: `npm run build` in `frontend/` must pass.
- Docker is available on this machine (`docker`, `docker compose`). The machine has little RAM
  (~2 GB free): limit each JVM's heap (`-XX:MaxRAMPercentage` + `mem_limit` in compose) and avoid
  unnecessary parallel builds.
