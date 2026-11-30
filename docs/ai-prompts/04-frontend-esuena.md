# Prompt 04: "E-sueña" frontend

Read CLAUDE.md first (mandatory STYLE RULES, also for TypeScript/React: no cryptic
.map().filter() chains when a loop or a named function reads better; small components with clear
names; short comments only where they help). Review the search-service API (`/api/itineraries`,
`/api/providers/status`, `/api/events` SSE) and ingestion-service (`POST /api/ingestions`).

Create `frontend/` with React + TypeScript + Vite.
"E-sueña" branding (a pun: the E from eDreams + "sueña", Spanish for "dreams"; it must NOT look like
eDreams: not its logo, nor its colors, nor its typography). Clean and modern, with a touch of subtle
humor about flights and dreams. Ideas: a text logo "E-sueña" with a little plane/cloud in CSS or
your own inline SVG; tagline "Flights that feel like a dream (and prices that aren't a nightmare)";
loader "Searching for flights... or dreaming them up"; empty state "Not even in our dreams did we find
that flight. Try dreaming a little cheaper"; provider down "Beta has fallen asleep"; ingestion button
"Wake up the providers". It should make people smile without being a clown. All UI text is in English.

Functionality (a working skeleton, it does not need to be polished to the maximum):
- Filters: origin, destination, max price, airline (simple inputs, IATA codes in uppercase).
- List/table of itineraries: airline, flights, route with stops, departure/arrival, final price.
- Infinite scroll with IntersectionObserver using `nextCursor` (keyset); stop asking when it is null.
- SSE banner: on receiving `ingestion-completed`, show "New dreamed-up flights: N" and allow refreshing.
- Provider status panel (OK / FAILED / TIMEOUT / CIRCUIT_OPEN) from SSE + `/api/providers/status`.
- A button to launch an ingestion (`POST /api/ingestions`) showing the result.
- An `src/api/` layer with named, typed functions; components in `src/components/`; hooks in `src/hooks/`.

nginx (`frontend/nginx.conf`):
- Serves the static build on port 80 with SPA fallback.
- `location /api/ingestions` → `http://ingestion-service:8081` (high read timeout, an ingestion
  can take ~20 s).
- `location /api/events` → `http://search-service:8082` with `proxy_buffering off`,
  `proxy_cache off`, `proxy_http_version 1.1`, `Connection ''`, `proxy_read_timeout 1h`
  (comment why: if nginx buffers, SSE does not arrive in real time).
- `location /api/` → `http://search-service:8082`.
`frontend/Dockerfile` multi-stage: node:22-alpine (npm ci && npm run build) → nginx:alpine.
Simple healthcheck. Vite dev server with an equivalent proxy for local development.

Run `npm install` and `npm run build` in `frontend/` and fix until it passes. Do commit the
package-lock.json (do not git commit yourself, just leave the files). End with a short summary.

COORDINATION NOTE: this phase touches ONLY files inside `frontend/`.
(An earlier version of this prompt also asked nginx to inject a service token for
`POST /api/ingestions`; that security layer was removed later, see SOLUTION.md.)
