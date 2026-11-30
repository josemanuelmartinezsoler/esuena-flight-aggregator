# Prompt 05: docker-compose, documentation and end-to-end verification

> Historical prompt. Its security parts (separate networks, `keygen`, Redis ACL, read-only user,
> 401 checks) were removed later; see "Scope" in SOLUTION.md.

Read CLAUDE.md (STYLE RULES) and review all the existing modules.

1. `docker-compose.yml` at the root:
   - `postgres` (postgres:16-alpine, pg_isready healthcheck, named volume), `redis`
     (redis:7-alpine, redis-cli ping healthcheck), `mock-providers`, `ingestion-service`,
     `search-service`, `frontend`.
   - `depends_on` with `condition: service_healthy` (search-service must also wait for
     ingestion-service to be healthy, because Flyway creates the schema).
   - Healthchecks of the Java services with actuator (`/actuator/health`), using a tool that exists
     in the runtime image (curl or wget; if it does not exist, install it in the Dockerfile or use
     another way).
   - Development environment variables with obvious defaults; modest `mem_limit` and
     `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=70` (the demo machine has little RAM).
   - SECURITY (phase 06): separate networks `edge` (only frontend/nginx publishes 8080:80 to the
     host), `backend` (ingestion, search, postgres, redis; NO published ports) and `providers` (only
     ingestion-service and mock-providers). An init service `keygen` with
     `depends_on: condition: service_completed_successfully`; read-only secrets/volumes;
     Redis with password + ACL; search-service with `esuena_reader`. Internal ports: mock 8090,
     ingestion 8081, search 8082. For debugging, document an optional `docker-compose.debug.yml`
     that publishes ports, but the default compose does NOT publish them.
   - Mock latency/error variables exposed so a provider can be taken down in the demo
     (for example `MOCK_BETA_ERROR_RATE=1.0`).
   - A documented `.env.example`.
2. `README.md`: what it is, architecture (ASCII or Mermaid diagram), how to start
   (`docker compose up --build`), URLs, how to launch an ingestion, how to take a provider down, how
   to run tests, repo structure.
3. SKELETON `SOLUTION.md` with the 3 sections requested by eDreams, filling in what is already known
   and marking with `TODO(Jose)` what Jose must complete:
   1. Architectural decisions and AI tools used: explain that all the code was generated with
      Claude CLI (Claude Code) in non-interactive mode (`claude -p`), guided by `CLAUDE.md` as style
      guide and context, in phases (link to `docs/ai-prompts/`), and that the human reviewed/decided
      the architecture (microservices: ingestion / search / frontend / mocks, light CQRS, an event
      channel for ingestion notices...).
   2. Data modeling and pagination up to 1M rows: schema, dedup_key, ON CONFLICT, composite
      indexes, keyset vs offset with numbers (leave a `TODO(Jose)` gap to paste EXPLAIN ANALYZE
      with 1M rows) and a script `scripts/seed-1m.sql` that generates 1M synthetic rows to measure it.
   3. Limitations and trade-offs: shared DB, event channel vs Kafka, synchronous ingestion over
      HTTP, no authentication, etc.
4. (SOLUTION.md may already have a "Security model" section: keep it and integrate it.)
   A `scripts/smoke-test.sh` that, with the compose up, checks: health of everything, ingestion POST
   through nginx (localhost:8080), search with nextCursor, that page 2 does not repeat page 1's ids,
   that SSE emits something (curl -N with a timeout), and security checks: that from the host only
   8080 answers (8081/8082/8090/5432/6379 closed) and, with `docker compose exec`, that calling the
   mocks without a token gives 401 and that ingestion without a token gives 401.
5. Verify for real: `docker compose up --build -d`, wait for healthy, run the smoke test and fix
   whatever fails (in any module). Build the images one at a time if RAM is tight
   (`docker compose build <service>`). When done leave the compose UP and report the real output of
   the smoke test. Do not git commit.
