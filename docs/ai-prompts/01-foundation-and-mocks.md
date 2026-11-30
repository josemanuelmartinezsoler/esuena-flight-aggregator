# Prompt 01: repo base + mock-providers

Read CLAUDE.md first (context, approved architecture and mandatory STYLE RULES).

Task for this session:
1. Create the root `pom.xml` (Maven multi-module, packaging pom, Java 21, the latest stable
   Spring Boot 3.x you know as parent or BOM, groupId `com.esuena`). Modules: `common`,
   `mock-providers`, `ingestion-service`, `search-service` (create only the first two with content
   now; declare the other two but you may comment them out in `<modules>` until they exist, so that
   `mvn verify` passes at the end of this session). Manage the versions of Resilience4j,
   Testcontainers, WireMock and ArchUnit in `dependencyManagement`.
2. `common`: minimal. Only neutral technical things (for example nothing, or NOT a `ProviderName`
   type: that is domain). If there is nothing genuine to share, leave an almost empty module with a
   README explaining why it is minimal (do not share domain between services).
3. `mock-providers`: Spring Boot app (port 8090) that simulates 3 GDS:
   - `GET /alpha/flights` → raw JSON: a list of itineraries.
   - `GET /beta/flights`  → deeply nested XML (for example <SearchResponse><Itineraries><Itinerary><Pricing>…
     <Segments><Segment><Carrier><Code>…).
   - `GET /gamma/flights` → streamed `text/plain`, one line per itinerary, comma-separated fields
     (header on the first line), written bit by bit to the OutputStream.
   - All three generate a DETERMINISTIC catalog (fixed seed) of itineraries that OVERLAP between
     providers (same flights with different prices → work for dedup) and some with dead legs
     (a segment arriving at an airport different from the one the next departs from) and invalid
     connections (negative connection time, or < 30 min, or > 24 h). Itineraries of 1-3 segments,
     real European airports (MAD, BCN, LIS, CDG, FCO, LHR, AMS, BER, MUC, DUB…), real airlines
     (IB, VY, UX, AF, KL, LH, FR, U2, TP, BA), near-future dates.
   - Size configurable by env (`MOCK_ITINERARIES_PER_PROVIDER`, default ~2000).
   - Random latency per provider configurable by env: `MOCK_ALPHA_MIN_LATENCY_MS`,
     `MOCK_ALPHA_MAX_LATENCY_MS`, `MOCK_ALPHA_ERROR_RATE` (0.0-1.0) and the same for BETA and GAMMA.
     Default 100-5000 ms and 0.15 of HTTP 500 errors.
   - Use virtual threads (`spring.threads.virtual.enabled=true`) and actuator with health.
   - Keep it cleanly separated: catalog generator, formatters (JSON/XML/CSV), chaos simulator
     (latency + errors), controllers.
   - Tests: unit tests for the generator (determinism, that there are overlaps and dead legs) and
     for the chaos simulator.
   - Multi-stage Dockerfile in `mock-providers/Dockerfile` (build with maven:3.9-eclipse-temurin-21,
     runtime eclipse-temurin:21-jre, the build context will be the repo root, healthcheck via
     actuator, `JAVA_TOOL_OPTIONS` with MaxRAMPercentage).
4. `.gitignore` (target/, node_modules/, frontend/dist/, .idea, etc.).

Follow the STYLE RULES of CLAUDE.md to the letter (no lambdas/chained streams, clear names, short
comments that justify decisions).
When done run `mvn -q -B verify` from the root and fix until it passes. Do not git commit.
End with a short summary of the files created.
