# E-sueña ✈️: Flight Aggregation & Cache Optimization System

Technical assessment for **eDreams ODIGEO**. E-sueña is a toy OTA that **ingests** itineraries from
3 simulated GDS (in JSON, XML and CSV), **deduplicates** them keeping the cheapest, applies a
**5% markup**, drops dead legs and impossible connections, and **serves** them through a
keyset-paginated search API and a **real-time dashboard**.

- Decisions, data modeling, pagination with 1M rows and trade-offs: **[SOLUTION.md](SOLUTION.md)**
- Code style rules (and the context Claude CLI reads): [CLAUDE.md](CLAUDE.md)
- Prompts the code was generated with, phase by phase: [docs/ai-prompts/](docs/ai-prompts/)

## Quick start

All you need is Docker (with Compose v2 and buildx; Docker Desktop includes everything). One
command that checks requirements, builds, starts and waits until it responds:

```bash
./scripts/start.sh        # or: make up
```

Manual equivalent:

```bash
docker compose up --build
```

Open **http://localhost:8080**. The first ingestion starts on its own ~15 s after the
ingestion-service boots, then every 5 min. There is no previous step.

> Is port 8080 taken? `ESUENA_HTTP_PORT=8088 docker compose up --build` (or put it in `.env`,
> see [.env.example](.env.example)).

The first build takes a few minutes (Maven downloads dependencies). If the machine is short on RAM,
build the images one at a time before starting:

```bash
for service in mock-providers ingestion-service search-service frontend; do
  docker compose build "$service"
done
docker compose up -d
```

## Architecture

Full diagrams (architecture, ingestion sequence, search and failures): [docs/architecture.md](docs/architecture.md).

| Service | What it does | Technology |
|---|---|---|
| `mock-providers` | Simulates 3 GDS with latency (100-5000 ms) and configurable HTTP 500 errors | Spring Boot, virtual threads, streamed responses |
| `ingestion-service` | Calls the 3 in parallel, parses, validates, deduplicates, applies markup, upserts and reports | Virtual threads, Resilience4j (TimeLimiter, Retry, CircuitBreaker), Jackson / StAX / streaming CSV, Flyway |
| `search-service` | Read-only search API, cache, provider status and SSE | Keyset `(final_price, id)`, opaque Base64 cursor, Redis with versioned key, `ingestion_run` polling |
| `frontend` | Dashboard and `/api` proxy | React + TypeScript + Vite served by nginx |
| `postgres` / `redis` | Data (light CQRS: ingestion writes, search reads) and search cache | Postgres 16, Redis 7 |

Each Java service follows Clean Architecture: `domain` (pure Java, no Spring) / `application` /
`infrastructure` / `api`. One ArchUnit test per service enforces it.

Ingestion flow: `@Scheduled` or `POST /api/ingestions` → 3 parallel calls (each provider with its
3 s TimeLimiter, Retry only on 500 and CircuitBreaker) → parsing → validation (dead legs, invalid
connections) → in-memory dedup → markup → batch upsert
`ON CONFLICT (dedup_key) DO UPDATE ... WHERE excluded.base_price < itinerary.base_price` →
report in the `ingestion_run` table → the search-service polls it every second, bumps the cache
version and notifies the dashboard over SSE. If a provider fails, the ingestion ends as `PARTIAL`
with the other two.

## URLs

Only nginx is published. Everything goes through **http://localhost:8080**:

| URL | What it is |
|---|---|
| http://localhost:8080/ | Dashboard |
| `GET /api/itineraries?origin=MAD&destination=CDG&maxPrice=300&carrier=IB&limit=20&cursor=...` | Search (all filters are optional) |
| `POST /api/ingestions` | Runs an ingestion now (max. 1 every 10 s per IP in nginx) |
| `GET /api/ingestions/latest` | Report of the latest ingestion |
| `GET /api/providers/status` | Status of each provider in the latest ingestion |
| `GET /api/events` | Server-Sent Events: `heartbeat` and `ingestion-completed` |
| `/healthz` | nginx health |

Examples:

```bash
# First page, then the next one with the cursor returned by the first
curl -s 'http://localhost:8080/api/itineraries?limit=5' | jq '{count, nextCursor, ids: [.items[].id]}'
curl -s 'http://localhost:8080/api/itineraries?limit=5&cursor=<nextCursor>' | jq '.items[].id'

# Watch the notices live (Ctrl+C to exit)
curl -N http://localhost:8080/api/events
```

The internal ports (8081, 8082, 8090, 5432, 6379) are **not** published. For debugging there is an
optional file that publishes them on `127.0.0.1` only:

```bash
docker compose -f docker-compose.yml -f docker-compose.debug.yml up -d
# Back to normal mode:
docker compose up -d
```

## Running an ingestion

- From the dashboard: the ingestion button.
- From the terminal:

  ```bash
  curl -s -X POST http://localhost:8080/api/ingestions | jq '{outcome, itinerariesStored, providers: [.providers[] | {provider, status}]}'
  ```

Possible responses: `200` with the report (`COMPLETE`, `PARTIAL` or `FAILED`), `409` if an
ingestion is already running, `429` if too many are launched in a row (nginx limit).

With the default configuration (latency up to 5 s and a 3 s TimeLimiter) it is **normal** for some
ingestions to end `PARTIAL`: it is exactly the behavior the brief asks for.

## Taking a provider down (partial results demo)

The mock's `MOCK_*` variables can be changed on the fly by recreating just that container:

```bash
# Beta always returns 500. Alpha and Gamma keep going; the ingestion ends PARTIAL and, after a
# few failures, Beta's circuit breaker opens (CIRCUIT_OPEN) and stops calling it.
MOCK_BETA_ERROR_RATE=1.0 docker compose up -d mock-providers

# "Clean" demo version: Alpha and Gamma also always answer in < 1.5 s.
MOCK_BETA_ERROR_RATE=1.0 MOCK_ALPHA_MAX_LATENCY_MS=1500 MOCK_GAMMA_MAX_LATENCY_MS=1500 \
  docker compose up -d mock-providers

# Back to normal
docker compose up -d mock-providers
```

Available variables (all documented in [.env.example](.env.example)):
`MOCK_{ALPHA,BETA,GAMMA}_ERROR_RATE`, `MOCK_{ALPHA,BETA,GAMMA}_MIN_LATENCY_MS`,
`MOCK_{ALPHA,BETA,GAMMA}_MAX_LATENCY_MS` and `MOCK_ITINERARIES_PER_PROVIDER`.

## Tests

```bash
# Backend: unit, architecture (ArchUnit) and integration tests (Testcontainers:
# real Postgres and Redis, so it needs Docker). From the root:
mvn -q -B verify

# Frontend: typecheck + build
cd frontend && npm ci && npm run build

# End-to-end with the compose running: health, ingestion through nginx, keyset (page 2 without
# repeated ids), SSE, ports closed on the host.
./scripts/smoke-test.sh          # uses ESUENA_HTTP_PORT from .env if it exists (default 8080)

# Browser e2e (Playwright) with the compose running: see "Guided demo" below.
cd e2e && npm ci && npm test
```

Measuring keyset vs offset with 1M rows (see SOLUTION.md, section 2):

```bash
docker compose exec -T postgres psql -U esuena -d esuena -v ON_ERROR_STOP=1 -f - < scripts/seed-1m.sql
docker compose exec -T postgres psql -U esuena -d esuena -f - < scripts/explain-keyset-vs-offset.sql
# Cleanup: DELETE FROM itinerary WHERE dedup_key LIKE 'seed%'; VACUUM FULL ANALYZE itinerary;
```

## Guided demo

Two Playwright projects run against the stack started with `docker compose up --build`. The base
URL defaults to `http://localhost:8095`; change it with `ESUENA_BASE_URL` (for example
`ESUENA_BASE_URL=http://localhost:8080`).

**Browser e2e tests** (`e2e/`): the dashboard loads, origin/destination and max price filters,
clearing filters, price ordering, infinite scroll and the provider status panel.

```bash
cd e2e
npm ci
npx playwright install chromium     # or reuse a local Chrome: PLAYWRIGHT_CHROMIUM_EXECUTABLE=/usr/bin/google-chrome
npm test                            # HTML report: npm run report
```

**Demo video** (`demo/record-demo.mjs`): records a guided tour of the dashboard (route search,
comparing itineraries, max price, infinite scroll, live provider status). It has an animated
cursor, smooth zoom, and captions in a column beside the app. The script renders frame by frame
and pipes the frames to ffmpeg, so `ffmpeg` must be installed. Output: `esuena-demo.mp4` (1920x1080,
30 fps, H.264) and four PNG stills.

```bash
# Optional, for a steady recording: no simulated 500s and short latencies
MOCK_ALPHA_ERROR_RATE=0 MOCK_BETA_ERROR_RATE=0 MOCK_GAMMA_ERROR_RATE=0 \
MOCK_ALPHA_MAX_LATENCY_MS=1200 MOCK_BETA_MAX_LATENCY_MS=1200 MOCK_GAMMA_MAX_LATENCY_MS=1200 \
  docker compose up -d mock-providers

cd demo
npm ci
npx playwright install chromium     # or PLAYWRIGHT_CHROMIUM_EXECUTABLE=/usr/bin/google-chrome
DEMO_OUTPUT_DIR=./recordings npm run record
```

Other variables: `FFMPEG_PATH` (default `ffmpeg`), and `DEMO_ORIGIN` / `DEMO_DESTINATION` (default
`LHR` / `ALC`). The mock catalog depends on the date, so pick a route with results if the default
has none. The script only removes nginx's anti-framing headers inside its own browser, so it can
put the dashboard in an iframe. The app's configuration is not changed.

## Operations

| What | How |
|---|---|
| See logs | `docker compose logs -f ingestion-service search-service` |
| Stop (keeping data) | `docker compose down` |
| Start from scratch (deletes the data) | `docker compose down -v` |
| Run a Java service outside Docker | `mvn -pl <service> spring-boot:run` (Postgres and Redis on localhost) |

Memory: each JVM has `mem_limit` (384-512 MB) and `-XX:MaxRAMPercentage=70`. The whole system
uses ~0.75 GB at rest.

## Repo structure

```
.
├── docker-compose.yml          # The whole system (healthchecks, only nginx publishes a port)
├── docker-compose.debug.yml    # Optional: publishes the internal ports on 127.0.0.1
├── .env.example                # Documented NON-secret variables (port, mock chaos, ingestion)
├── pom.xml                     # Maven multi-module (Java 21, Spring Boot 3)
├── common/                     # Minimal on purpose: no shared domain (see its README)
├── mock-providers/             # Simulated GDS: Alpha (JSON), Beta (XML), Gamma (streamed CSV)
├── ingestion-service/          # Parallel, resilient ingestion, dedup, markup, upsert, Flyway
├── search-service/             # Keyset API, versioned Redis cache, SSE
├── frontend/                   # React + TS + Vite dashboard and nginx.conf
├── e2e/                        # Playwright browser tests of the dashboard
├── demo/                       # Playwright + ffmpeg script that records the guided demo video
├── scripts/
│   ├── start.sh                # One-command start for reviewers
│   ├── smoke-test.sh           # End-to-end check with the compose running
│   ├── seed-1m.sql             # 1M synthetic itineraries to measure pagination
│   └── explain-keyset-vs-offset.sql
├── docs/
│   ├── ai-prompts/             # Prompts of each phase (code generated with Claude CLI)
│   └── architecture.md         # Mermaid diagrams
├── CLAUDE.md                   # Context + style rules (read by Claude CLI)
└── SOLUTION.md                 # Delivery: decisions, data and pagination, trade-offs
```
