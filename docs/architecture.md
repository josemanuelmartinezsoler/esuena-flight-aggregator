# Architecture and flows

Companion to [SOLUTION.md](../SOLUTION.md). All diagrams are Mermaid and render on GitHub.

## 1. System overview

Only nginx publishes a port; everything else is reachable only inside the Docker network.

```mermaid
%%{init: {"theme":"base","flowchart":{"nodeSpacing":45,"rankSpacing":60,"curve":"basis"},"themeVariables":{"fontSize":"16px","fontFamily":"Arial, sans-serif","lineColor":"#222222","primaryTextColor":"#111111"}}}%%
flowchart LR
    browser(["Browser"]):::client

    nginx["frontend<br/>nginx + React SPA<br/>reverse proxy, :8080"]:::edge
    ingestion["ingestion-service :8081<br/>writes data and reports<br/>virtual threads + Resilience4j"]:::service
    search["search-service :8082<br/>reads data and reports<br/>keyset + cache + SSE"]:::service
    pg[("PostgreSQL 16<br/>itinerary + ingestion_run")]:::store
    redis[("Redis 7<br/>search cache only")]:::store
    mocks["mock-providers :8090<br/>Alpha JSON / Beta XML / Gamma CSV<br/>100-5000 ms latency, random 500s"]:::external

    browser -->|"HTTP :8080"| nginx
    nginx -->|"POST /api/ingestions<br/>rate limited"| ingestion
    nginx -->|"GET /api/itineraries<br/>/api/providers/status<br/>/api/events (SSE)"| search
    ingestion -->|"3 parallel calls"| mocks
    ingestion -->|"batch upsert ON CONFLICT<br/>+ report row"| pg
    search -->|"keyset SELECT<br/>poll ingestion_run every 1 s"| pg
    search <-->|"GET/SET cache"| redis

    classDef client fill:#FFFFFF,stroke:#222222,stroke-width:2px,color:#111111
    classDef edge fill:#FFE9A8,stroke:#222222,stroke-width:2px,color:#111111
    classDef service fill:#C9DAFF,stroke:#222222,stroke-width:2px,color:#111111
    classDef store fill:#D5F0D8,stroke:#222222,stroke-width:2px,color:#111111
    classDef external fill:#E6DAFF,stroke:#222222,stroke-width:2px,color:#111111
```

## 2. Ingestion sequence

```mermaid
%%{init: {"theme":"base","themeVariables":{"fontSize":"15px","fontFamily":"Arial, sans-serif","primaryTextColor":"#111111","actorBkg":"#C9DAFF","actorBorder":"#222222","actorTextColor":"#111111","lineColor":"#222222","signalColor":"#222222","signalTextColor":"#111111","noteBkgColor":"#FFE9A8","noteTextColor":"#111111","noteBorderColor":"#222222","activationBkgColor":"#E6E6E6","sequenceNumberColor":"#FFFFFF"}}}%%
sequenceDiagram
    autonumber
    participant T as Scheduler / POST
    participant I as ingestion-service
    participant P as 3 providers
    participant DB as PostgreSQL
    participant S as search-service
    participant B as Dashboard (SSE)

    T->>I: trigger
    I->>I: tryLock (already running: 409)
    par virtual threads
        I->>P: Alpha (JSON)
        I->>P: Beta (XML)
        I->>P: Gamma (CSV)
    end
    Note over I,P: per call: Retry > CircuitBreaker > TimeLimiter 3 s.<br/>A failing provider yields PARTIAL; the others continue.
    P-->>I: itineraries from the providers that answered
    I->>I: validate (dead legs, connection 30 min - 24 h)
    I->>I: apply the markup of each provider (ALPHA, BETA, GAMMA)
    I->>I: dedup by SHA-256 key, keep the cheapest final price
    I->>DB: batch upsert (500 rows) ON CONFLICT ... WHERE new final_price < current
    I->>DB: INSERT report into ingestion_run (failure here does not fail the run)
    I-->>T: report COMPLETE / PARTIAL / FAILED
    S->>DB: poll ingestion_run every 1 s (anything newer?)
    S->>S: INCR search:version (cache invalidated)
    S-->>B: SSE ingestion-completed
```

## 3. Search flow (cache-aside + keyset)

```mermaid
%%{init: {"theme":"base","flowchart":{"nodeSpacing":40,"rankSpacing":50,"curve":"basis"},"themeVariables":{"fontSize":"16px","fontFamily":"Arial, sans-serif","lineColor":"#222222","primaryTextColor":"#111111"}}}%%
flowchart TD
    req["GET /api/itineraries<br/>origin, destination, maxPrice, carrier, limit, cursor"]:::step
    key["cache key = search:v{version}:{sha256(filters + limit + cursor)}"]:::step
    hit{"Redis hit?"}:::decision
    fast["return cached page"]:::ok
    sql["PostgreSQL keyset query<br/>WHERE (final_price, id) > (:lastPrice, :lastId)<br/>ORDER BY final_price, id<br/>LIMIT n + 1"]:::store
    store["store page in Redis (TTL 60 s)"]:::step
    resp["return page + nextCursor (null on last page)"]:::ok

    req --> key --> hit
    hit -->|"yes"| fast
    hit -->|"no, or Redis down"| sql --> store --> resp

    classDef step fill:#FFFFFF,stroke:#222222,stroke-width:2px,color:#111111
    classDef decision fill:#FFE9A8,stroke:#222222,stroke-width:2px,color:#111111
    classDef ok fill:#D5F0D8,stroke:#222222,stroke-width:2px,color:#111111
    classDef store fill:#C9DAFF,stroke:#222222,stroke-width:2px,color:#111111
```

## 4. Provider call protection (Resilience4j, per provider)

```mermaid
%%{init: {"theme":"base","flowchart":{"nodeSpacing":35,"rankSpacing":40,"curve":"linear"},"themeVariables":{"fontSize":"16px","fontFamily":"Arial, sans-serif","lineColor":"#222222","primaryTextColor":"#111111"}}}%%
flowchart LR
    retry["Retry<br/>3 attempts, only on HTTP 500<br/>backoff 300 ms x2 + jitter"]:::layer
    cb["CircuitBreaker<br/>window 10, min 5<br/>opens at 50% failures, 30 s"]:::layer
    tl["TimeLimiter<br/>3 s per attempt"]:::layer
    http["HTTP call<br/>to the provider"]:::call

    retry --> cb --> tl --> http

    classDef layer fill:#C9DAFF,stroke:#222222,stroke-width:2px,color:#111111
    classDef call fill:#E6DAFF,stroke:#222222,stroke-width:2px,color:#111111
```

Resulting provider status: `OK`, `FAILED`, `TIMEOUT` or `CIRCUIT_OPEN`. The ingestion outcome is
`COMPLETE`, `PARTIAL` or `FAILED` depending on the three results.

## 5. Failure behaviour

| Failure | Behaviour |
|---|---|
| Provider returns HTTP 500 | Retried up to 3 times with exponential backoff and jitter; then `FAILED` for that provider |
| Provider slower than 3 s | `TimeLimiter` cuts the call (`TIMEOUT`); not retried |
| Provider keeps failing | `CircuitBreaker` opens for 30 s (`CIRCUIT_OPEN`), no calls made |
| Second ingestion while one runs | `409 Conflict` (in-memory lock; use a distributed lock with several replicas) |
| Redis down, search | Cache treated as a miss; query goes to PostgreSQL (300 ms Redis timeout) |
| Report not readable | Search skips it and keeps reading newer ones; cache still expires after 60 s |
