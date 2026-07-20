# The `microservice` module

`microservice` is the template you copy to start a real service. Out of the box it ships almost
no business logic — just application bootstrap, JPA/audit wiring, and baseline configuration. The
whole point of the module is the *recipe* for adding a resource to it, which this guide walks
through end-to-end.

**Tech stack**: Spring Boot 3.4.5 (Spring MVC, not WebFlux/Ktor), Kotlin 2.0.21, Java 21, Spring
Data JPA + Hibernate, Flyway-managed PostgreSQL schema, springdoc OpenAPI (webmvc-ui), optional
Hibernate Envers for audit history. No messaging — this is a REST + database service, full stop.

## 1. What ships in `src/main`

| File | Purpose |
|---|---|
| `Application.kt` | `@SpringBootApplication` entry point. `fun main` just calls `runApplication<Application>()` — nothing else. |
| `config/JpaConfig.kt` | `@EnableJpaAuditing(auditorAwareRef = "auditorAware")` plus the `AuditorAware<String>` bean every `AuditableEntity` uses to fill its `updated_by` column. |
| `application.yml` / `application-local.yml` | Base config and the local-dev profile. See [Configuration](#2-configuration) below. |
| `logback-spring.xml` | JSON console + JSON file logging (via the shared `logback/json-appender.xml` include). |
| `db/migration/V1__baseline.sql` | An intentionally empty Flyway baseline — it just establishes Flyway's schema history table. Your first real resource's migration is `V2__create_<table>_table.sql`. |

`config/JpaConfig.kt`:

```kotlin
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
class JpaConfig {
  // "system" is the fallback for requests with no resolved principal (internal jobs,
  // unauthenticated calls) - that's expected, not a placeholder for missing wiring.
  @Bean
  fun auditorAware(accessor: CurrentPrincipalAccessor): AuditorAware<String> =
    AuditorAware { Optional.of(accessor.current()?.subject ?: "system") }
}
```

That's the entire hand-written `src/main` business logic. Everything else — entities, DTOs,
mappers, repositories, services, controllers — is what *you* add for your resources, following
the recipe in [section 5](#5-adding-a-new-rest-resource-end-to-end).

## Project layout: `src/main` vs `src/test`

- **`src/main/kotlin/.../microservice/`** — real application code. This is where every resource
  you build lives: `domain/`, `entity/`, `mapper/`, `repository/`, `service/`, `controller/`, plus
  `src/main/resources/db/migration/` for Flyway SQL. If you're adding a feature, it goes here.

- **`src/test/kotlin/.../microservice/`** — contains a full **`Widget`** resource
  (`domain/Widget.kt`, `entity/WidgetEntity.kt`, `contract/widget/WidgetRequest.kt` +
  `WidgetResponse.kt`, `mapper/WidgetMapper.kt`, `repository/WidgetRepository.kt`,
  `service/WidgetService.kt`, `controller/WidgetController.kt`) plus its own migration at
  `src/test/resources/db/migration/V2__create_widget_table.sql`.

  **Widget is not a real feature and is never shipped.** Its own doc comment says it plainly:

  > Throwaway sample resource, test-only: exists purely to give the `common-test` DSL/scenario
  > builder something real to exercise over HTTP (CRUD, pagination, audit trail, exception
  > mapping). Never shipped in `main`.

  It only exists on the test classpath so the `common-test` module (and this module's own E2E
  tests — `WidgetCrudE2ETest`, `WidgetAuditTrailE2ETest`, `WidgetExceptionMappingE2ETest`,
  `WidgetOpenApiContractE2ETest`) has a real, working resource to run its scenario DSL against.
  Treat it as a **worked example to read**, not a package to extend. One deliberate deviation
  from the real recipe: because Widget must stay entirely inside `src/test` and never touch
  `src/main` of either `microservice` or `common-library`, its `WidgetRequest`/`WidgetResponse`
  live under `microservice`'s own test package (`microservice.contract.widget`) instead of
  `common-library`'s `common.contract.widget` — for a real resource, scaffolding puts those two
  files in `common-library` (see [section 5](#5-adding-a-new-rest-resource-end-to-end)). Every
  other pattern — validation groups, mapper shape, service/controller structure — is identical to
  what you'll write for real.

## 2. Configuration

`application.yml` (base config, active in every profile):

```yaml
spring:
  application:
    name: microservice
  jpa:
    hibernate:
      ddl-auto: validate
common:
  security:
    verification-mode: jwks
logging:
  file:
    name: logs/microservice.log
management:
  tracing:
    sampling:
      probability: 1.0
  endpoints:
    web:
      exposure:
        include: health, info, metrics
  endpoint:
    health:
      probes:
        enabled: true
      show-details: when-authorized
```

Key settings and why they're there:

- **`spring.jpa.hibernate.ddl-auto: validate`** — Hibernate never creates or alters schema. Flyway
  owns the schema; at startup Hibernate just checks your entities match what Flyway already
  migrated, and fails fast if they don't. This means **you always write the Flyway migration
  yourself** before an entity can reference its table — there's no auto-DDL escape hatch.
- **`common.security.verification-mode: jwks`** — this service verifies bearer tokens itself
  against a JWKS endpoint (`common.security.jwk-set-uri`, set per environment — locally via
  `application-local.yml`, in deployed environments via `etc/cloud/*/microservice`). The
  alternative, commented in the file, is `verification-mode: gateway`, which trusts a token an
  upstream gateway/IdP already verified and skips the local signature check.
- **`logging.file.name: logs/microservice.log`** — JSON file logging in addition to JSON console
  (see `logback-spring.xml`), so logs are both human-tailable locally and shippable from a file in
  deployed environments.
- **`management.tracing.sampling.probability: 1.0`** — trace every request. Fine for a template/
  low-traffic service; dial down for high-throughput production services.
- **`management.endpoints.web.exposure.include: health, info, metrics`** + **health probes
  enabled** — actuator exposes just enough for orchestration (liveness/readiness probes) and
  basic ops visibility, not the full actuator surface.
- **Actuator's access decision is explicit, not inherited.** `AuthorizationInterceptor`'s default
  `permit-paths`/`authenticated-paths` (see `docs/common-library.md` §4) keep `/actuator/health`
  and `/actuator/info` open for orchestrator probes, while `/actuator/metrics` requires a resolved
  principal — regardless of whatever `common.security.authorization.default-policy` this service
  chooses for its own endpoints.

`application-local.yml` (the `local` Spring profile):

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/microservice
    username: microservice
    password: microservice
common:
  security:
    jwk-set-uri: http://localhost:8090/default/jwks
```

Points at a local Postgres and a local mock IdP (`navikt/mock-oauth2-server`, started by
`etc/local/docker-compose.yml`). To call the API by hand locally, mint a token at
`http://localhost:8090/default/debugger` and pass it as a bearer token.

## 3. Running it

```bash
# Run the app (needs the local profile's datasource + mock IdP running — see below)
./gradlew :microservice:bootRun --args='--spring.profiles.active=local'

# Run the test suite (unit + E2E, spins up Testcontainers as needed)
./gradlew :microservice:test

# Full build (compile, test, lint, package the fat jar)
./gradlew :microservice:build
```

For the complete local stack — Postgres, the mock OAuth2 server, and everything wired together
with docker-compose — see the [local development guide](./local-development.md); this doc doesn't
duplicate that flow.

## 4. Adding a new REST resource end-to-end

This is the main event. The recipe below mirrors exactly how `Widget` was built (module structure
aside — Widget lives in `src/test`, yours goes in `src/main`). We'll use `Order` as the running
example.

### Step 1 — Write the domain class

`src/main/kotlin/.../microservice/domain/Order.kt`. A plain data class, no annotations. It must
declare `val id: UUID? = null` exactly — nullable `UUID`, defaulted to `null` — because the
scaffolder checks for that identity shape before generating anything:

```kotlin
package io.github.ankushtripathi.setup.microservice.domain

import java.util.UUID

data class Order(
  val id: UUID? = null,
  val reference: String,
  val quantity: Int,
)
```

### Step 2 — Write the Flyway migration

`src/main/resources/db/migration/V2__create_order_table.sql` (next unused `V<n>`, table name is
the resource name lowercased/snake_case). Every non-audit domain field needs a matching column
with matching nullability; the five audit columns (`id`, `created_at`, `updated_at`, `updated_by`,
`version`) belong to `AuditableEntity`, not your domain class — always include them verbatim:

```sql
CREATE TABLE "order" (
    id UUID PRIMARY KEY,
    reference VARCHAR(100) NOT NULL UNIQUE,
    quantity INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    updated_by VARCHAR(255),
    version BIGINT
);
```

This step is not optional and not automatable: `ddl-auto: validate` means Hibernate will refuse to
start if the schema doesn't already match your entity, and the scaffolder explicitly refuses to
invent migration SQL for you.

### Step 3 — Run `/scaffold-resource`

```
/scaffold-resource Order
```

The [`scaffold-resource` skill](../code/.claude/skills/scaffold-resource/SKILL.md) parses the
domain class and the migration you just wrote, cross-checks every non-audit field against its
column (name, nullability), and — only if both preconditions hold and none of the four target
files already exist — generates:

- `microservice/src/main/kotlin/.../microservice/entity/OrderEntity.kt` — JPA entity, with
  `@Column(nullable=…, length=…, unique=…)` inferred straight from the SQL.
- `common-library/src/main/kotlin/.../common/contract/order/OrderRequest.kt` — a single request
  DTO reused across create/update/delete/query via validation-group markers, with
  `@NotBlank`/`@NotNull`/`@Size` inferred from `NOT NULL`/`VARCHAR(n)`, and a `// TODO: validation`
  marker left on every field for anything semantic the schema can't express (`@Email`, `@Past`,
  `@Pattern`, …).
- `common-library/src/main/kotlin/.../common/contract/order/OrderResponse.kt` — extends
  `BaseResponse` (`id`, `createdAt`, `updatedAt`, `updatedBy` plus your fields).
- `microservice/src/main/kotlin/.../microservice/mapper/OrderMapper.kt` — extends
  `ResourceMapper<Order, OrderEntity, OrderRequest, OrderResponse>`, with `TODO("map manually")`
  left on anything it can't mechanically copy.

It refuses (with a clear message naming the exact mismatch or the exact pre-existing file) rather
than guess or overwrite — if you see that, fix the named issue and re-run.

After scaffolding, go through every `// TODO: validation` and `TODO("map manually")` by hand —
those markers exist precisely because they need human judgment.

### Step 4 — Hand-write the repository, service, and controller

The scaffolder stops at the entity/DTO/mapper quartet. Repository, service, and controller follow
the `Widget` pattern exactly (`src/test/kotlin/.../microservice/{repository,service,controller}/`
— read as reference, don't extend).

**Repository** — a thin `JpaRepository`, plus whatever derived-query methods your service needs:

```kotlin
interface OrderRepository : JpaRepository<OrderEntity, UUID> {
  fun existsByReference(reference: String): Boolean
}
```

**Service** — owns transactions, duplicate checks, and not-found handling:

```kotlin
@Service
class OrderService(
  private val repository: OrderRepository,
  private val mapper: OrderMapper,
) {
  @Transactional
  fun create(order: Order): OrderEntity {
    ensureReferenceAvailable(order.reference)
    return repository.save(mapper.toEntity(order))
  }

  fun get(id: UUID): OrderEntity = findOrThrow(id)

  fun list(pageable: Pageable): Page<OrderEntity> = repository.findAll(pageable)

  @Transactional
  fun update(id: UUID, order: Order): OrderEntity {
    val entity = findOrThrow(id)
    if (!entity.reference.equals(order.reference)) {
      ensureReferenceAvailable(order.reference)
    }
    entity.reference = order.reference
    entity.quantity = order.quantity
    return repository.save(entity)
  }

  @Transactional
  fun delete(id: UUID) {
    repository.delete(findOrThrow(id))
  }

  private fun ensureReferenceAvailable(reference: String) {
    if (repository.existsByReference(reference)) {
      throw ConflictException(
        StandardErrorCodes.General.Conflict,
        "Order with reference '$reference' already exists",
      )
    }
  }

  private fun findOrThrow(id: UUID): OrderEntity =
    repository.findById(id).orElseThrow {
      ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound, "Order", id)
    }
}
```

The pattern: a duplicate on create/rename throws `ConflictException` (→ 409, mapped by the shared
exception handler); a missing id throws `ResourceNotFoundException` (→ 404). Both take a
`StandardErrorCodes` entry so the error body carries a stable machine-readable code, not just a
message.

**Controller** — thin, delegates to the service, converts through the mapper. Note the same
`OrderRequest` DTO is reused for create and update, distinguished only by which validation group
is activated on `@Validated`:

```kotlin
@RestController
@RequestMapping("/api/orders")
class OrderController(
  private val service: OrderService,
  private val mapper: OrderMapper,
) {
  @PostMapping
  fun create(
    @Validated(OnCreateValidationGroup::class) @RequestBody request: OrderRequest,
  ): ResponseEntity<OrderResponse> {
    val created = service.create(mapper.toDomain(request))
    return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(created))
  }

  @GetMapping("/{id}")
  fun get(@PathVariable id: UUID): OrderResponse = mapper.toResponse(service.get(id))

  @GetMapping
  fun list(pageable: Pageable): PagedResponse<OrderResponse> =
    mapper.toPagedResponse(service.list(pageable))

  @PutMapping("/{id}")
  fun update(
    @PathVariable id: UUID,
    @Validated(OnUpdateValidationGroup::class) @RequestBody request: OrderRequest,
  ): OrderResponse = mapper.toResponse(service.update(id, mapper.toDomain(request)))

  @DeleteMapping("/{id}")
  fun delete(@PathVariable id: UUID): ResponseEntity<Void> {
    service.delete(id)
    return ResponseEntity.noContent().build()
  }
}
```

Every endpoint here inherits `common.security.authorization.default-policy` (`permit_all` by
default - see `docs/common-library.md` §4). Lock down individual endpoints with
`@RequireRoles`/`@Authenticated` as needed - `WidgetController.delete` in `microservice`'s test
sources does this with `@RequireRoles("widget:admin")`, exercised end-to-end by
`WidgetAuthorizationE2ETest`.

`list` takes a plain Spring `Pageable` (bound from `?page=&size=&sort=` query params) and returns
`PagedResponse<OrderResponse>` — the module's standard paginated-list envelope
(`content`, `page`, `size`, `totalElements`, `totalPages`, `hasNext`), built via
`mapper.toPagedResponse(page)`, which every generated `ResourceMapper` gets for free.

### Step 5 — Write E2E tests

Write scenario-driven E2E tests against the new endpoints the same way `WidgetCrudE2ETest`,
`WidgetAuditTrailE2ETest`, and `WidgetExceptionMappingE2ETest` do, using the `common-test`
scenario DSL. That DSL, its fixtures, and how to point it at your resource are covered in the
[common-test guide](./common-test.md) — this doc won't duplicate it.

### Optional: `--history` for audit-history resources

```
/scaffold-resource Order --history
```

Adds `@Audited` (`org.hibernate.envers.Audited`) as a class-level annotation on `OrderEntity`,
turning on Hibernate Envers row-versioning for that table. Hibernate Envers itself
(`org.hibernate.orm:hibernate-envers`) is already a dependency of `microservice`
(`build.gradle.kts` — `implementation(libs.hibernate.envers)`), so you don't need to touch Gradle.
What you still have to do by hand afterward:

- Add the `order_aud` migration (mirrors `order`'s columns plus Envers' `rev` and `revtype`
  columns) and, if this is the first `--history` resource in the service, the shared `revinfo`
  table migration — Envers needs both to exist before it can write revisions. The skill
  deliberately never writes migration SQL for you, `--history` included.

## 5. Docker

The `Dockerfile` is a two-line contract: build the jar with Gradle first, then package it into a
minimal, non-root runtime image.

```dockerfile
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring
COPY build/libs/microservice-*.jar app.jar
RUN chown spring:spring app.jar
USER spring

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

Build and run it:

```bash
./gradlew :microservice:build          # produces build/libs/microservice-*.jar
docker build -t microservice ./code/microservice
docker run -p 8080:8080 microservice
```

The image never builds the jar itself — `docker build` will fail with a missing-file error if you
skip the Gradle build first. For the full containerized local stack (this image plus Postgres and
the mock IdP via docker-compose), see the [local development guide](./local-development.md).

## 6. Gotchas

- **No `application-dev.yml` / `application-uat.yml` / `application-prod.yml` in this repo, on
  purpose.** Only `application.yml` (base) and `application-local.yml` (local dev) are committed.
  Deployed-environment config is injected via Kubernetes ConfigMaps/Secrets instead of
  environment-specific YAML files baked into the image — see the
  [deployment and CI/CD guide](./deployment-and-cicd.md) for how that's wired.
- **`ddl-auto: validate` means the migration comes first, always.** There's no auto-DDL fallback:
  if you write the entity before the Flyway migration, or the two disagree on a column, the app
  fails to start (Hibernate) or the scaffolder refuses to generate (before you even get that far).
  Migration-then-scaffold, never the other way round.
- **`/scaffold-resource` never overwrites.** If any of the four target files already exists, it
  stops and names which ones. If you need to regenerate one, delete it first (or hand-edit it
  directly — that's expected once the TODOs are resolved).
- **Widget is not a resource to extend.** It's a fixture kept entirely under `src/test` so
  `common-test` has something real to exercise. Read it for the pattern; put your own resources
  under `src/main`.
