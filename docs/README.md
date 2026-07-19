# Setup — template documentation

This is a Kotlin / Spring Boot microservice starter kit. It gives you a working, opinionated
service (`microservice`) plus a reusable library of cross-cutting concerns (`common-library`) and
a test harness (`common-test`), and everything needed to run it locally, lint/build it
consistently, and deploy it to Kubernetes across environments.

These docs are user guides, not API reference — each one explains *what a feature is, why it
exists, and how to actually use it*, with copyable commands and code. If you're new here, read
them in this order:

1. **[Local development](./local-development.md)** — get the whole stack running on your machine
   in one command (`./etc/local/start.sh`): Postgres, a local mock identity provider, and the
   service itself. Start here if you just want to see it run.
2. **[The `microservice` module](./microservice.md)** — the template you actually build on. Covers
   its layout, configuration, and — most importantly — the full recipe for adding a new REST
   resource end-to-end (domain class → migration → scaffolding → repository/service/controller →
   tests).
3. **[`common-library`](./common-library.md)** — the auto-configured library every service in this
   repo depends on: standardized HTTP client (resilience, auth propagation, logging), exception
   handling, observability, JWT-based security context, pagination/API contract conventions,
   OpenAPI enrichment, persistence auditing, and validation helpers. One line
   (`implementation(project(":common-library"))`) and you get all of it, tunable via `common.*`
   properties.
4. **[`common-test`](./common-test.md)** — the test harness (`testImplementation(project(":common-test"))`)
   that gives you a ready-made integration test base class, a fluent HTTP client for hitting your
   running app, JWT test-token minting, a downstream-stub for resilience testing, and a
   given/when/then scenario DSL.
5. **[Development workflow](./development-workflow.md)** — the shared Gradle build conventions
   (`buildSrc`), everyday commands (`build`, `test`, `ktlintFormat`, `detekt`), the code-style and
   static-analysis policy, and how to extend the template with a new module.
6. **[Deployment & CI/CD](./deployment-and-cicd.md)** — the Kubernetes base manifests and
   per-environment (dev/uat/prod) Kustomize overlays, the CI/CD build/test/deploy scripts, and the
   checklist for adding a brand-new service to the deployment topology.

## Quick start

```bash
# Run the full stack locally (Postgres + mock IdP + the service)
./etc/local/start.sh

# From code/, the everyday build/test/lint loop
cd code
./gradlew build
./gradlew test
./gradlew ktlintFormat detekt
```

See [local-development.md](./local-development.md) for the full walkthrough, including how to
mint a bearer token and call the running service.

## What this template gives you

- A working Spring Boot service with JWT-based principal resolution, consistent error responses,
  request tracing/metrics, resilient outbound HTTP calls, pagination, and OpenAPI docs — all
  wired up before you write a single line of business logic.
- A repeatable pattern for adding new resources, including a Claude Code skill
  (`/scaffold-resource <Name> [--history]`) that generates the boilerplate Entity/Request/
  Response/Mapper quartet for you — see [microservice.md § 4](./microservice.md#4-adding-a-new-rest-resource-end-to-end).
- A test harness that spins up real Postgres + a real JWKS endpoint via Testcontainers, so your
  integration tests exercise the actual HTTP stack instead of mocks.
- Shared Gradle conventions so every module gets the same linting, static analysis, and packaging
  behavior without repeating build boilerplate.
- A Kubernetes deployment topology (base manifests + dev/uat/prod overlays) and the scripts a CI
  pipeline would call, ready to wire up.
