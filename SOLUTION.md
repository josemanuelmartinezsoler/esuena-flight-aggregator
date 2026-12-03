# SOLUTION: E-sueña

How to run it: [README.md](README.md). Diagrams: [docs/architecture.md](docs/architecture.md).

## 1. Architecture decisions and AI tools

### AI tools

The code was generated with **Claude Code**, phase by phase, guided by [CLAUDE.md](CLAUDE.md)
(approved architecture + style rules: readable loops, descriptive names, short comments only for
non-obvious decisions). Each phase ended with green tests and its own commit.

| Phase | Prompt | Result |
|---|---|---|
| 01 | [foundation and mocks](docs/ai-prompts/01-foundation-and-mocks.md) | Maven multi-module, 3 mock GDS |
| 02 | [ingestion-service](docs/ai-prompts/02-ingestion-service.md) | Parallel resilient ingestion, dedup, markup, upsert |
| 03 | [search-service](docs/ai-prompts/03-search-service.md) | Keyset API, Redis cache, SSE |
| 04 | [frontend](docs/ai-prompts/04-frontend-esuena.md) | React + TS dashboard behind nginx |
| 05 | [compose, docs, verify](docs/ai-prompts/05-compose-docs-verify.md) | Docker Compose, smoke test |
| 06 | [security](docs/ai-prompts/06-security-model.md) | JWT, key generation, Redis ACL (**removed later**, see Scope) |
| 07 | Interactive review session | Removed what the brief does not ask for, translated everything to English, cut comments to the key ones, added airport autocomplete and more mock data, fixed macOS issues, added `scripts/start.sh` |

The AI wrote most of the code; my work was to make it defensible: run it from scratch, pass the
tests and the smoke test, repeat the 1M-row measurement, and understand every decision well
enough to change it live.

### Key decisions

| Decision | Why | Alternative discarded |
|---|---|---|
| **Ingestion and search as separate services** | Opposite workloads: heavy batch writes vs fast reads. They scale and fail independently. | Monolith: simpler, but ingestion competes with searches for CPU and connections. |
| **One shared Postgres** (ingestion writes, search reads) | One schema owner (Flyway in ingestion). Plenty for this volume. | A separate read DB: purer, doubles infrastructure. |
| **Ingestion report in a table** (`ingestion_run`), polled every second | Search must know when data changed to renew its cache and notify the dashboard. No extra infrastructure. | Kafka / Redis Streams: worth it with more consumers or volume. |
| **Virtual threads** | Calling 3 slow providers is mostly waiting; blocking code stays readable and still runs in parallel. | WebFlux: as efficient, much harder to read. |
| **Resilience4j per provider** | TimeLimiter 3 s, Retry ×3 only on HTTP 500, CircuitBreaker (50% of 10 calls). A failing provider gives `PARTIAL`, never a failed ingestion. | Hand-written timeouts. |
| **Clean Architecture** | Pure-Java `domain`; ports isolate HTTP, Postgres and Redis. ArchUnit enforces it. | none |
| **Redis cache, versioned key, 60 s TTL** | Invalidation is one `INCR`. TTL is the safety net. If Redis fails, search goes to Postgres. | `SCAN` + `DEL`: slow and racy. |
| **SSE** for real time | One direction, plain HTTP, auto-reconnect. | WebSockets: two-way, not needed. |

## 2. Data modeling and pagination up to 1M rows

**Schema** ([V1](ingestion-service/src/main/resources/db/migration/V1__create_itinerary.sql)): one
`itinerary` table. `dedup_key CHAR(64) UNIQUE`, prices as `NUMERIC(12,2)` (exact money),
`final_price = base + markup`, segments as `JSONB` (always read whole, never filtered: no JOIN
needed), times as `TIMESTAMPTZ`. 1M rows take ~670 MB.

**Dedup.** "Identical itinerary" = same airline, flight numbers, airports and departure times,
written canonically and hashed with SHA-256. Price and provider are not part of the key.
- In memory: within one ingestion (~15,000 itineraries), apply each provider's markup, then keep the cheapest per key.
- In Postgres: batch upsert of 500 rows:
  `ON CONFLICT (dedup_key) DO UPDATE ... WHERE excluded.final_price < itinerary.final_price`.
  One atomic, idempotent statement; the row is only rewritten if the new final price is cheaper.

**Markup per provider.** Each GDS has its own markup (5% by default, set by env). Markup runs before
dedup because the customer pays the final price: with different markups, the cheapest base price is not
always the cheapest sellable one. When a provider's markup changes, its stored rows are repriced once at
startup; [V3](ingestion-service/src/main/resources/db/migration/V3__create_applied_markup.sql) keeps the
markup each provider was last priced with (`applied_markup`), so a normal boot only reads three rows.

Before dedup, itineraries with dead legs or connections under 30 min / over 24 h are dropped.

**Volume.** One ingestion every 5 min × ~15,000 itineraries ≈ **4.3M processed per day**, above the
brief's 100k–1M. The database was tested with 1M rows.

**Indexes** end in the sort columns and start with the filters:
`(origin, destination, final_price, id)`, `(carrier, final_price, id)`, `(final_price, id)`.

**Keyset, not offset.**

```sql
WHERE ... AND (final_price, id) > (:lastPrice, :lastId)
ORDER BY final_price, id
LIMIT :limit + 1        -- the extra row tells whether there is a next page
```

The cursor is opaque (Base64 of `price|id`). `OFFSET 500000` reads and throws away 500,000 rows,
and shifts if data changes between pages. Keyset jumps straight to the position through the index:
page 500,000 costs the same as page 1. Trade-off: no "jump to page 37" and no cheap total count,
which an infinite-scroll flight list does not need.

| 1M rows, my machine | Time | Blocks read |
|---|---|---|
| Page 500,000 with `OFFSET` | **24,379 ms** | 502,507 |
| Same page with keyset | **0.56 ms** | 25 |

Reproduce with [seed-1m.sql](scripts/seed-1m.sql) and [explain-keyset-vs-offset.sql](scripts/explain-keyset-vs-offset.sql).

<details>
<summary>EXPLAIN (ANALYZE, BUFFERS) output</summary>

```
OFFSET 500000
 Limit (actual time=24376.804..24376.964 rows=21 loops=1)
   ->  Index Scan using idx_itinerary_price on itinerary (actual time=0.059..24311.745 rows=500021 loops=1)
         Buffers: shared hit=225396 read=277111
 Execution Time: 24379.448 ms

Keyset
 Limit (actual time=0.216..0.263 rows=21 loops=1)
   ->  Index Scan using idx_itinerary_price on itinerary (actual time=0.215..0.261 rows=21 loops=1)
         Index Cond: (ROW(final_price, id) > ROW(484.21, 400303))
         Buffers: shared hit=23 read=2
 Execution Time: 0.562 ms
```

</details>

## 3. Limitations and trade-offs

| Limitation | Why I accept it | In production |
|---|---|---|
| Shared database | Simplest thing that works at this volume. | Read replica for search. |
| Report written in a separate transaction from the data | If the process dies in between, search misses one notice; the 60 s cache TTL heals it. | Transactional outbox. |
| Price only goes down (until a markup change or the next ingestion) | It is what the brief asks: keep the cheapest. A lower markup can raise a stored winner's price until the next ingestion replaces it. | Price per provider with expiry; real GDS prices also go up. |
| Synchronous `POST /api/ingestions` (up to ~20 s) | Easy to test; the report comes back in the response. | `202 Accepted` + result over SSE. |
| In-memory "one ingestion at a time" lock | Single ingestion instance. | Distributed lock (Postgres advisory lock / ShedLock). |
| Polling a table, not a broker | One report every 5 min. | Kafka with more consumers or events. |
| No authentication | Flight search is public; the brief does not ask for it. | OIDC for users, JWT or mTLS between services. |
| Minimal observability | Enough for a demo. | Prometheus metrics, OpenTelemetry tracing. |

## Scope: what I left out on purpose

An earlier version had service JWTs, a key-generation service, Redis ACLs, separate DB users, a
Bulkhead and an event bus. I removed them: the brief does not ask for them, and I prefer a smaller
system where I can defend every piece. What remains is cheap: only nginx publishes a port,
queries are parameterized, and manual ingestions are rate-limited.
