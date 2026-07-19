# Running the stack locally

This guide gets you from a fresh clone of this template to a running `microservice`
backed by Postgres and a local fake identity provider, and shows you how to call it.

## 1. Prerequisites

You only need one thing to run the full stack:

- **Docker** and **Docker Compose** (the `docker compose` CLI plugin — `docker compose version`
  should work). Everything in this guide — Postgres, the mock IdP, and the microservice
  itself — runs as containers via `etc/local/docker-compose.yml`.

If you also want to run Gradle commands directly on your host (run tests, run the app
outside a container, use an IDE debugger, etc.) rather than only via the containerized
service, you'll additionally need:

- **Java 21** — the project's Gradle build (`code/buildSrc/.../microservice-conventions.gradle.kts`)
  pins a Java 21 toolchain.
- Nothing else — the repo ships its own Gradle wrapper at `code/gradlew`, so a separate
  Gradle install isn't required.

## 2. One-command quickstart

From the repo root:

```bash
./etc/local/start.sh
```

This does exactly three things, in order:

1. **Bootstraps your env file.** The script `cd`s into `etc/local/` and, if `etc/local/.env`
   doesn't already exist, copies `etc/local/.env.local.example` to `etc/local/.env`. This only
   happens once — if `.env` is already there, it's left untouched, so any local edits you've
   made to it survive re-runs.
2. **Builds and starts the containers.** It runs `docker compose up -d --build`, which builds
   the `microservice` image from `code/microservice` (via its `Dockerfile`) and starts all
   three services defined in `etc/local/docker-compose.yml`, detached.
3. **Respects startup order via `depends_on`.** The `microservice` service declares
   `depends_on: [postgres, mock-oauth2-server]`, so Compose starts Postgres and the mock IdP
   first. Note `depends_on` only waits for those containers to *start*, not for Postgres to be
   ready to accept connections — Spring Boot's own connection retry/startup handles the rest.

There is no separate database migration step to run. **Flyway migrations execute
automatically** as part of the Spring Boot application's startup (it's on the classpath as
`flyway-core` / `flyway-database-postgresql`), so the schema is up to date by the time the
app reports itself healthy.

The first run will take a little while (pulling `postgres:16-alpine` and
`ghcr.io/navikt/mock-oauth2-server:5.0.2`, plus building the microservice image). Subsequent
runs are much faster.

## 3. What's running

| Service              | Container port | Host port | What it is                                                              |
|-----------------------|:--:|:--:|--------------------------------------------------------------------------|
| `postgres`             | 5432 | 5432 | Postgres 16, database/user/password all `microservice`                   |
| `mock-oauth2-server`   | 8090 | 8090 | A local fake IdP/JWKS server (navikt/mock-oauth2-server) used to mint real, verifiable JWTs for local dev |
| `microservice`         | 8080 | 8080 | The Spring Boot application itself, running with `SPRING_PROFILES_ACTIVE=local` |

The `microservice` container is wired to the other two via environment variables set in
`etc/local/docker-compose.yml`:

```yaml
environment:
  SPRING_PROFILES_ACTIVE: local
  SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/microservice
  SPRING_DATASOURCE_USERNAME: microservice
  SPRING_DATASOURCE_PASSWORD: microservice
  COMMON_SECURITY_JWK_SET_URI: http://mock-oauth2-server:8090/default/jwks
```

Note these use the Docker Compose service names (`postgres`, `mock-oauth2-server`) as
hostnames, since containers resolve each other by service name on the Compose network. If
you instead run the app directly on your host with Gradle (`./gradlew bootRun` with the
`local` profile), `code/microservice/src/main/resources/application-local.yml` points at
`localhost` instead, since in that case there's no container network:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/microservice
common:
  security:
    jwk-set-uri: http://localhost:8090/default/jwks
```

Either way, the two Postgres containers and mock IdP still need to be up (`docker compose up -d postgres mock-oauth2-server` from `etc/local/`) for that to work, since only the app itself would be running outside Docker.

## 4. Getting an auth token and calling the API

### Minting a token

The `mock-oauth2-server` container is a stand-in identity provider — not something you'd run
in a real environment, just enough to mint real, signature-verifiable JWTs locally, signed
with keys the microservice can verify against `http://mock-oauth2-server:8090/default/jwks`.

**Interactively, in a browser:** visit

```
http://localhost:8090/default/debugger
```

and use the form there to mint a token by hand (you can set the subject and any claims you
want).

**Scriptably, from the command line:**

```bash
curl -s -X POST http://localhost:8090/default/token \
  -d "grant_type=client_credentials" \
  -d "client_id=microservice-local" \
  -d "client_secret=whatever" \
  -d "scope=openid" | jq -r '.access_token'
```

(the mock server accepts effectively any client id/secret/scope for the `default` issuer —
this isn't a real credential check, it's a fixture for local testing). Save the resulting
token to a shell variable for convenience:

```bash
TOKEN=$(curl -s -X POST http://localhost:8090/default/token \
  -d "grant_type=client_credentials" \
  -d "client_id=microservice-local" \
  -d "client_secret=whatever" \
  -d "scope=openid" | jq -r '.access_token')
```

### Calling the microservice

Pass the token as a bearer token on requests to the microservice:

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/actuator/health
```

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8080/v3/api-docs
```

**Caveat — there is no `/api/widgets` endpoint to call in the running app.** This template
ships a `WidgetController` (`@RequestMapping("/api/widgets")`), but it lives under
`code/microservice/src/test/kotlin/.../controller/WidgetController.kt` — it's a demo resource
used by the integration tests, not by the shipped application. The Docker image is built
from the packaged boot jar (`build/libs/microservice-*.jar`, copied into the image by
`code/microservice/Dockerfile`), which — like any Spring Boot jar task — only contains
compiled `src/main` classes, not `src/test`. So Widget's routes exist only while running
`./gradlew test` (or otherwise loading the test source set); they are **not** reachable on
`localhost:8080` when the stack is started via `start.sh`/`docker compose`.

Until you scaffold your own resource (see the `scaffold-resource` skill for generating a new
Entity/Request/Response/Mapper quartet from a domain class), the two endpoints above are
your practical smoke-test targets:

- `GET /actuator/health` — liveness/readiness (exposed endpoints are `health`, `info`,
  `metrics` per `application.yml`).
- `GET /v3/api-docs` — the OpenAPI document generated by springdoc for whatever controllers
  currently exist in `src/main` (empty of application paths until you add one).

One more important nuance: the bearer token above isn't actually required for either of
those calls to succeed. The security wiring shipped in `common-library`
(`SecurityContextFilter`, installed by `SecurityContextAutoConfiguration`) only *resolves* a
principal from the `Authorization` header when present and puts it in a thread-local for
your application code/audit columns to read — per its own doc comment, "a missing,
unparseable, or unverifiable header simply means no principal for this request — the chain
always proceeds; this filter is observability-only, never an authorization gate." There's no
`spring-boot-starter-security` dependency and no `SecurityFilterChain` rejecting
unauthenticated requests. In other words: today, nothing in the running app actually returns
401 for a missing token — enforcing that is left to whatever controllers/services you build
on top of `CurrentPrincipalAccessor`. The token flow above is what you'll want once you add
endpoints that check the resolved principal.

## 5. Logs and troubleshooting

All commands below are run from `etc/local/` (or add `-f etc/local/docker-compose.yml` if
you're elsewhere).

**Tail logs for one service:**

```bash
docker compose logs -f microservice
```

```bash
docker compose logs -f postgres
docker compose logs -f mock-oauth2-server
```

**Rebuild after changing application code:** `start.sh` always passes `--build`, so
re-running it picks up code changes:

```bash
./etc/local/start.sh
```

or, equivalently, from `etc/local/`:

```bash
docker compose up -d --build microservice
```

**Reset just the database** (drop all data, let Flyway re-migrate from scratch on next
boot):

```bash
docker compose down postgres -v
docker compose up -d postgres
```

(then restart `microservice` so it reconnects/re-migrates cleanly, e.g. `docker compose
restart microservice`).

## 6. Tearing down

From `etc/local/`:

```bash
docker compose down
```

Stops and removes the three containers, but **keeps** the named `postgres-data` volume — use
this for a normal "I'm done for now" shutdown; your database contents will still be there
next time you run `start.sh`.

```bash
docker compose down -v
```

Also removes the `postgres-data` volume, wiping all Postgres data. Use this when you want a
completely clean slate (e.g. testing migrations from zero, or your local schema/data has
drifted and you just want to start over).

## 7. Customizing your local environment

Local configuration lives in `etc/local/.env`, which `start.sh` creates for you from the
committed template `etc/local/.env.local.example`:

```bash
POSTGRES_DB=microservice
POSTGRES_USER=microservice
POSTGRES_PASSWORD=microservice
SPRING_PROFILES_ACTIVE=local
```

`etc/local/.env` is listed in the root `.gitignore` (`etc/local/.env`), so it's safe to edit
it with local-only secrets or overrides — it will never be committed. Since `docker
compose` automatically loads a `.env` file from the directory it's run in, any variables you
add there are picked up the next time you run `docker compose up` (or `start.sh`) from
`etc/local/`.
