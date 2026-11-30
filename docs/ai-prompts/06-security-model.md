# Prompt 06: security model (defense in depth proportional to a local demo)

> Historical prompt. This whole phase was removed from the code later because the brief does not
> ask for security; see "Scope" in SOLUTION.md. It is kept to show the process honestly.

Read CLAUDE.md (mandatory STYLE RULES: readable, no lambdas/chained streams except DSLs that
require them, and then with named methods, and comments that justify each security decision).
Review mock-providers, ingestion-service and search-service as they are.
Level: Senior Backend interview at eDreams. Do NOT invent cryptography: use Spring Security
(OAuth2 Resource Server + Nimbus JOSE) to sign/validate.

1. RS256 service JWT (lifetime ~5 min, `iss=esuena-ingestion`, suitable `aud`, `scope` claim):
   - ingestion-service SIGNS tokens with its private key (loaded from a file/secret by env, for
     example `SERVICE_JWT_PRIVATE_KEY_PATH`) with `scope=providers:read` and caches them until shortly
     before they expire. It adds them as `Authorization: Bearer` in calls to the mocks.
   - mock-providers validates with the PUBLIC KEY (Resource Server, `NimbusJwtDecoder.withPublicKey`),
     requires `SCOPE_providers:read` on `/alpha|beta|gamma/**`; actuator health stays public.
   - ingestion-service is also a Resource Server: `POST /api/ingestions` requires
     `SCOPE_ingestion:trigger`; `GET /api/ingestions/latest` and health may be public (justify).
   - search-service: search and SSE are public and read-only (justify in a comment).
2. nginx adds the token toward ingestion WITHOUT secrets in the browser and WITHOUT the private key
   in nginx. Recommended mechanism (implement it unless you see a clearly better one, and justify it):
   an init service `keygen` generates the RSA pair and also mints, with the private key, a
   long-lived token with minimal scope `ingestion:trigger` (for example 24 h, `sub=edge-nginx`),
   leaves it in a volume/secret that nginx reads on startup (`envsubst` or an `include` of a file
   with `proxy_set_header Authorization "Bearer ...";`). This way the browser never sees the token
   and nginx never sees the private key. Document the trade-off (long token with minimal scope vs an
   internal token endpoint) and the path to production.
3. Least privilege:
   - search-service uses the read-only Postgres user `esuena_reader` (Flyway in ingestion or a
     Postgres init script; GRANT SELECT and default privileges).
   - Redis with password and ACL: user `ingestion` (may XADD to the `ingestion-events` stream and
     what is needed), user `search` (XREAD/XREADGROUP of the stream + GET/SET/INCR/EXPIRE on
     `search:*`), `default` disabled. `redis/users.acl` file generated or templated from env.
   - Everything through environment variables; no secrets in the code.
4. Keys and .env: `scripts/generate-keys.sh` (+ `make keys`) generates in `secrets/` (in .gitignore)
   the RSA pair, the nginx token, and random Postgres/Redis passwords, and writes `.env` if it does
   not exist. EVEN BETTER: a `keygen` service in docker-compose (small image with openssl, for
   example alpine/openssl or a java image with a small main) that generates what is missing in a
   shared volume and finishes (`service_completed_successfully` in depends_on), so that
   `docker compose up --build` works WITHOUT a previous step. Use Docker secrets/read-only volumes
   where it fits. Documented `.env.example`. Verify that `secrets/` and `.env` are in .gitignore.
5. Docker networks (apply it in docker-compose.yml if it exists; otherwise leave a
   `docs/security-compose-notes.md` with the exact block for the compose phase to integrate):
   - `edge`: only nginx (frontend) publishes a port to the host (8080).
   - `backend`: ingestion, search, postgres, redis, with no published ports.
   - `providers`: only ingestion-service and mock-providers.
6. Integration tests (must pass with `mvn -q -B verify`):
   - mock-providers: no token → 401; wrong scope → 403; valid token → 200.
   - ingestion-service `POST /api/ingestions`: no token → 401; wrong scope → 403;
     valid token → 2xx (providers simulated with WireMock or with the mocked port).
   - Unit test of the token issuer (signature verifiable with the public key, expires in ~5 min,
     correct scope). Adjust the existing tests that break because of security.
7. SOLUTION.md (create it if it does not exist, with the sections requested by eDreams), "Security
   model" section:
   - threat model (what we protect, from whom: browser, compromised internal network, impersonated
     provider, ingestion abuse, credential leakage);
   - API key vs JWT vs mTLS table with reasons;
   - path to production: a real IdP (Keycloak/Auth0), OAuth2 client credentials, mTLS via a service
     mesh, Vault/Secrets Manager and key rotation (JWKS with `kid`);
   - include literally the sentence: "I chose defense in depth proportional to a local demo; the
     design does not change when moving to production, only the token issuer."
Run `mvn -q -B verify` from the root and fix until it passes. Do not git commit. Short summary at the end.
