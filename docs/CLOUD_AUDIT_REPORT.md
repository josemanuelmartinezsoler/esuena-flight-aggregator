# Cloud audit report: branch `book/english-and-demo`

Scope: a security audit with fixes, an English review, a visual redesign of the dashboard, and a
live web demo with a fallback video. **No functional change**: endpoints, API contracts, database
schema, data formats and the dashboard's behaviour, roles, labels and selectors are as before.
The e2e suite passes unchanged.

| Commit | What |
|---|---|
| `bc4b847` | Security hardening (price DoS, XXE, CSRF, SSE limits, containers) |
| `bf671ff` | Dashboard redesign (CSS only) and before/after screenshots |
| `9f56587` | Live web demo, fallback video, demo scripts, README |
| this commit | This report |

## 1. Tests

All suites were run on the final code, with the stack up for e2e and smoke.

| Suite | Command | Result |
|---|---|---|
| Java unit + integration (Testcontainers) | `mvn -q -B verify` (root) | **156 passed, 0 failed, 0 skipped**: mock-providers 29, ingestion-service 53, search-service 74 (baseline before this branch: 147; 9 new tests) |
| Frontend typecheck + build | `npm run build` in `frontend/` | **passed** |
| Browser e2e (Playwright) | `npm test` in `e2e/` | **9 passed, 0 failed** (unchanged tests; also 9/9 before the redesign) |
| Smoke test | `scripts/smoke-test.sh` | **22 checks OK, 0 failed** |
| Live demo browser check | `npm run demo:check` in `demo/` | **7 checks OK, 0 failed** (autoplay, pause, skip, take control, search after hand-over, no JS errors) |
| Live demo typecheck + build | `npm run demo:build` in `demo/` | **passed** |
| npm audit | `npm audit` in `frontend/`, `e2e/`, `demo/` | **0 vulnerabilities** in each |

The frontend has no unit test suite; the e2e suite covers it.

## 2. Security findings and fixes

| Severity | Finding | Fix |
|---|---|---|
| **High** | `GET /api/itineraries?maxPrice=1e999999999` (or a cursor whose price is `1e999999999`) made `BigDecimal.toPlainString`/`setScale` allocate gigabytes. `-XX:+ExitOnOutOfMemoryError` then killed search-service: one unauthenticated request was a full denial of service (reproduced: 502 and "Terminating due to java.lang.OutOfMemoryError"). | `PriceMagnitude.isReasonable` (domain, pure Java) caps a price at 15 digits on each side of the decimal point. `SearchCriteria` and `PageCursor` reject larger values, so the API answers 400. Verified live: 400, and the service stays healthy. Tests: 3 criteria, 1 cursor, 1 integration. |
| Medium | The same unbounded `BigDecimal` came from provider payloads into ingestion-service's `Money`. | `Money` rejects amounts with more than 15 digits on either side. Such an itinerary is discarded like any other invalid one. 3 tests. |
| Low/Medium | `POST /api/ingestions` has no authentication (by design) and could be triggered cross-site by any page the user visited (CSRF). | nginx answers 403 when `Sec-Fetch-Site` is `cross-site` or `same-site`. Same-origin calls and non-browser clients (curl, scripts) are unaffected. Verified live. |
| Low | SSE connections (`/api/events`) were unbounded per client, so a client could exhaust the worker connections. | `limit_conn` of 20 streams per IP, with status 429. |
| Low | The nginx master process ran as root inside the frontend container. | The image runs as the `nginx` user (pid and cache dirs owned by it, the `user` directive removed). The app containers already ran as uid 10001. |
| Low | Containers kept the default Linux capabilities. | `cap_drop: ALL` and `no-new-privileges` for the 4 app containers; `no-new-privileges` for Postgres and Redis (they need their capabilities to start). |
| Low | The dashboard was published on `0.0.0.0:8080`, reachable from the whole LAN. | It is published on `127.0.0.1` by default; `ESUENA_HTTP_BIND=0.0.0.0` opts back in. |
| Info | Beta XML parser: XXE was already blocked (`SUPPORT_DTD=false`, no external entities). | Defense in depth: `ACCESS_EXTERNAL_DTD` and `ACCESS_EXTERNAL_SCHEMA` set to empty. Test: an external entity pointing to a local file is never read. |
| Info | Missing browser hardening headers. | `Permissions-Policy`, `Cross-Origin-Opener-Policy` and `Cross-Origin-Resource-Policy` added; `client_max_body_size 16k`. The CSP, `X-Frame-Options`, `nosniff` and `Referrer-Policy` were already there. |
| Info | Dead development-token code in `vite.config.ts`, left over from a removed auth phase. | Removed. |
| Info | Postgres password hard-coded in compose. | `POSTGRES_PASSWORD` / `DB_PASSWORD` via environment, with the obvious dev default `esuena_dev_password` (documented in `.env.example`). |
| Info | `.gitignore` did not cover key files. | `*.pem`, `*.key`, `*.p12`, `*.jks` and `id_rsa*` added. `.env` was already ignored. |
| Info | WireMock 3.13.2 (test scope). | 3.13.3. Spring Boot is already on the latest 3.5.x patch. |

Reviewed and found sound, no change needed:
- All SQL is parameterized (`KeysetSearchQuery`, the upsert, the `ingestion_run` poller and publisher).
- Cursors are size-limited (100 characters) and validated.
- Request parameters are validated (limit 1-200, IATA codes, carrier).
- The CSV parser is streaming and rejects malformed rows.
- No CORS is configured, so the API is same-origin only.
- Actuator exposes only `health` and `info` and is not proxied by nginx.
- `POST /api/ingestions` is rate limited (1 every 10 s per IP) and protected by a lock.
- Git history: 7 earlier commits, scanned. The only credential is the documented dev password; no keys or tokens. Tracked files contain no `.env`, keys or tokens.

Accepted residual risks (documented, not changed because changing them would change behaviour or
the schema):
- `ProblemDetail` echoes the invalid input in its `detail`. It is JSON with `nosniff`, so there is no XSS.
- The provider `failureDetail` shows internal messages such as "Network error: request timed out".
- Redis has no password. It is on the internal network only, with no published port.
- search-service uses the same database user as ingestion, with a read-only Hikari pool. A dedicated reader role needs schema/init changes.
- The XML and CSV readers have no explicit size bound. The 3 s TimeLimiter caps them.
- There is no HSTS: the stack serves plain HTTP on localhost.

## 3. English review

- All docs, scripts, comments, commit messages and demo captions are in English.
- A scan for Spanish words outside the UI brand name "E-sueña" found nothing.
- The README demo section was rewritten for the live demo.
- The wrong e2e base URL in the README (`8095`) was corrected to `8080`.
- The README now documents `ESUENA_HTTP_BIND` and the localhost bind.

**UI language (flag for the owner):** the brief said the UI must stay in Spanish, but the UI on
`main` is already in **English**. CLAUDE.md requires English everywhere, and the unchanged e2e
suite asserts English text ("Flight search", "Search flights", "30 flights loaded", …). Translating
the UI would break the "e2e must pass unchanged" requirement and would be a visible functional
change. The UI copy was therefore left as it is. If a Spanish UI is wanted, it is a separate
change that also needs the e2e assertions updated.

## 4. Redesign notes

The redesign is bright and minimal, in a Tesla/SpaceX spirit, and it is CSS only
(`frontend/src/styles.css`). The markup, copy, ARIA roles, labels and test IDs are unchanged.

- Light canvas (`#f5f6f8`), white surfaces, softer borders and layered shadows. Inter throughout, tighter letter spacing on headings.
- Hero: a 56 px headline over a soft light gradient. The filters become one floating search console with uppercase micro-labels and 52 px controls.
- Itinerary cards: more air, dark carrier badges, 24 px times, 26 px prices, a flight-path line with end dots, a subtle hover lift and a fade-in on load.
- Panels, stat grid and buttons are restyled to match. Motion uses one 0.25 s ease curve.

Screenshots at 1440x900, in `docs/redesign/`: `before-*.png` and `after-*.png`, each set covering
the dashboard, a filtered search, an ingestion and the full page. Capture them with
`npm run screenshots -- after` in `demo/`.

## 5. Demo status

**Live web demo (main deliverable): done.**
- `demo/site/` is a self-contained static page, about 380 KB. It runs the real, unmodified dashboard on an in-page sample backend that keeps the real API contracts.
- An autoplay guided tour runs on top of it, lasting about 45 s. It has an animated cursor, eased zoom and pan, English captions and per-step progress, covering 7 steps: intro, price ordering, filters, keyset next page, provider status, manual ingestion with its live update, and outro.
- Controls: Pause, Skip and Take control (also with the keyboard, and through `postMessage`). After the tour, the viewer can use the dashboard freely.
- It is embeddable in an iframe. An 800x450 frame was checked.
- Sources are in `demo/live/`. Build with `npm run demo:build`, check with `npm run demo:check`.

**Fallback video: done.**
- `demo/esuena-demo.mp4`: 1920x1080, 30 fps, H.264, about 41 s, 7.6 MB.
- Rendered from the live demo with `npm run demo`, frame by frame on Playwright's fake clock.

The earlier studio recorder (`npm run record`) is kept.

## 6. Blockers and sandbox limitations

- **`docker compose up --build` could not be run as is in the cloud sandbox.** The Maven stage inside the build containers cannot reach Maven Central (PKIX: the sandbox proxy's CA is not trusted inside Docker builds). For the e2e and smoke runs, the stack was started with an *uncommitted*, local-only compose override. It reuses jars and `dist` built on the host, with the same runtime stages as the committed Dockerfiles. The committed Dockerfiles and compose are the ones to use on a normal machine.
- **No online CVE database was reachable for Maven.** The GitHub advisory API is outside this session's scope, Dependabot is disabled on the repository, and `api.osv.dev` is blocked by the sandbox network. The dependency evidence is therefore: Spring Boot on its latest 3.5.x patch, WireMock bumped, and `npm audit` clean. A Dependabot or OSV scan on a normal machine is recommended.
