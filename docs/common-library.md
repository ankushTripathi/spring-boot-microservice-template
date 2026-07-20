# common-library user guide

`common-library` is the auto-configuration module every microservice in this repo depends on. You
pull it in with one line:

```kotlin
dependencies {
  implementation(project(":common-library"))
}
```

and get seven Spring Boot auto-configurations for free, registered via
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`:

1. `ObservabilityWebAutoConfiguration`
2. `ObservabilityAsyncAutoConfiguration`
3. `ExceptionHandlingAutoConfiguration`
4. `SecurityContextAutoConfiguration`
5. `ClientAutoConfiguration`
6. `PaginationAutoConfiguration`
7. `OpenApiAutoConfiguration`

Every bean they contribute is `@ConditionalOnMissingBean` (and usually `@ConditionalOnClass` too),
so nothing here is "magic you can't touch" — anything can be overridden by declaring your own bean
of the same type, or disabled/tuned via `common.*` properties. This guide walks through each
feature area: what it gives you, why it exists, and how to configure or override it.

---

## 1. Standardized HTTP client

**What it is.** `ClientAutoConfiguration` contributes a `RestClientCustomizer` — not a competing
`RestClient.Builder` bean — so it layers onto Spring Boot's own auto-configured builder. That
matters: Micrometer Tracing already instruments Boot's auto-configured `RestClient`, and if you
built a second, separate `RestClient.Builder` bean yourself you'd silently lose that tracing
instrumentation. Because this is a customizer, any `RestClient.Builder` you `@Autowired` still
gets tracing *and* everything below.

Only active when Resilience4j is on the classpath (`@ConditionalOnClass(CircuitBreaker::class)`).

### What you get, per downstream host

- **Circuit breaker + bulkhead**, keyed per `"<host>:<port>"` so one flaky downstream can't trip
  the breaker or exhaust the concurrency budget for calls to a different, healthy downstream.
- **Retry, but only for safe HTTP methods** (`GET`, `PUT`, `DELETE` by default) — retrying a
  non-idempotent `POST`/`PATCH` risks a duplicate side effect if the server processed the request
  but the response was lost in transit. Retry wraps outermost, so a retried attempt re-runs every
  inner interceptor too (fresh auth header, fresh log line each attempt).
- **Auth propagation, opt-in per host.** If a `CurrentPrincipalAccessor` bean is present (it is,
  by default — see [Security context](#4-security-context)), the interceptor forwards the
  current request's raw bearer token to outbound calls, but **only** to hosts you've explicitly
  listed in `common.client.auth-propagation.trusted-hosts`. The list is empty by default: no
  token leaves your service until you say so. It never overwrites an `Authorization` header
  you've already set yourself.
- **Structured request/response logging** with a header allowlist. Only header names present in
  `common.client.logging.header-allowlist` get logged, and `Authorization` /
  `Proxy-Authorization` / `Cookie` / `Set-Cookie` are hard-excluded regardless of what you put in
  the allowlist — so a misconfigured allowlist can't leak secrets.
- **Downstream error translation.** If a peer service (also built on this library) returns its
  `ErrorResponse` JSON body, `DownstreamErrorTranslator` reconstructs it as *this* library's own
  exception hierarchy — `ResourceNotFoundException` for 404, `UnauthorizedException` for 401,
  `ForbiddenException` for 403, `ConflictException` for 409, `ServerException` for other 5xx,
  `ClientException` for other 4xx — keyed off the HTTP **status code**, not the peer's raw
  `errorCode` integer (that integer's bit layout is only guaranteed within one service; see
  [Exception handling](#2-exception-handling)). If the body isn't a parseable `ErrorResponse`
  (e.g. you're calling a third-party API), it falls back to `RestClient`'s normal
  `HttpClientErrorException`/`HttpServerErrorException` — external calls behave exactly as they
  would without this library.

### How to use it

Just inject `RestClient.Builder` as usual — you don't wire any of this manually:

```kotlin
@Service
class InventoryClient(restClientBuilder: RestClient.Builder) {
  private val restClient = restClientBuilder.baseUrl("http://inventory-service").build()

  fun getStock(sku: String): StockLevel =
    restClient.get().uri("/stock/{sku}", sku).retrieve().body(StockLevel::class.java)
      ?: throw ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound, "StockLevel", sku)
}
```

If `InventoryClient` calls a host outside `trusted-hosts`, no `Authorization` header is added. If
`inventory-service` throws a 404 with an `ErrorResponse` body, the exception you catch here is a
`ResourceNotFoundException`, not a raw `HttpClientErrorException` — it flows straight into
[`GlobalExceptionHandler`](#2-exception-handling) with the right status code, no extra
try/catch needed.

### Configuration — `common.client.*`

```yaml
common:
  client:
    connect-timeout-millis: 3000
    read-timeout-millis: 5000
    resilience:
      retryable-methods: [GET, PUT, DELETE]
      retry-max-attempts: 3
      retry-wait-duration-millis: 200
      circuit-breaker-failure-rate-threshold: 50.0
      circuit-breaker-sliding-window-size: 20
      circuit-breaker-wait-duration-in-open-state-seconds: 30
      bulkhead-max-concurrent-calls: 25
    logging:
      header-allowlist: [] # e.g. [X-Request-Id, X-Correlation-Id]
    auth-propagation:
      trusted-hosts: [] # e.g. [inventory-service, billing-service]
```

**Gotcha:** `auth-propagation.trusted-hosts` matches `request.uri.host` exactly. If you call
`http://inventory-service:8080/...`, list `inventory-service`, not the full URL.

---

## 2. Exception handling

**What it is.** A ready-made exception hierarchy plus a `@ControllerAdvice`
(`GlobalExceptionHandler`) that turns any thrown exception into a consistent JSON `ErrorResponse`
body with the right HTTP status — **you never write a per-service `@ControllerAdvice`.** This is
wired via `@Import` in `ExceptionHandlingAutoConfiguration`, because a consuming service's own
component scan (rooted at its own base package) never reaches
`io.github.ankushtripathi.common`, so without that explicit import the handler would never be
picked up.

### The exception hierarchy

```
BaseApplicationException (abstract, carries an ErrorCode + timestamp + optional details)
├── ClientException            → 400 Bad Request (fallback for this branch)
│   ├── ResourceNotFoundException → 404 Not Found
│   ├── UnauthorizedException      → 401 Unauthorized
│   ├── ForbiddenException         → 403 Forbidden
│   ├── ConflictException          → 409 Conflict
│   └── ValidationException        → 400 Bad Request (carries field-level errors)
└── ServerException            → 500 Internal Server Error (fallback for this branch)
    └── DBException                → 500 Internal Server Error (carries sqlErrorCode/sqlState if caused by a SQLException)
```

### What a service developer actually does

Just throw the right exception from your service code:

```kotlin
@Service
class OrderService(private val orderRepository: OrderRepository) {
  fun getOrder(id: UUID): Order =
    orderRepository.findById(id).orElseThrow {
      ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound, "Order", id)
    }

  fun cancel(order: Order) {
    if (order.status == OrderStatus.SHIPPED) {
      throw ConflictException(StandardErrorCodes.General.Conflict, "Order already shipped, cannot cancel")
    }
    // ...
  }
}
```

No controller-level try/catch, no manual `ResponseEntity` building. `GlobalExceptionHandler`
catches `BaseApplicationException` and maps its runtime type to a status code (most-specific
subclasses checked before their `ClientException`/`ServerException` fallback). The resulting body:

```json
{
  "errorCode": 18874369,
  "errorCodeHex": "0x1200001",
  "message": "Resource of type Order with ID 3fa8... not found",
  "path": "/orders/3fa8...",
  "timestamp": "2026-07-20T10:15:30Z",
  "details": { "resourceType": "Order", "resourceId": "3fa8..." }
}
```

The handler also normalizes exceptions you didn't throw yourself, so they still come back in this
shape:

- `MethodArgumentNotValidException` / `ConstraintViolationException` (bean validation failures) →
  400, with `details` populated as a field → message map.
- `EmptyResultDataAccessException` → 404 (`ResourceNotFoundException` under the hood).
- Any other `SQLException` / `DataAccessException` → 500, translated to a `DBException` via
  `SqlExceptionMapper`, which classifies the SQL state (`23xxx` → constraint violation, `08xxx` →
  connection error, `42xxx`/`22xxx` → query error, else generic DB error).
- `IllegalArgumentException` / `IllegalStateException` → 400.
- Anything else (`Throwable`) → 500, with a generic "An unexpected error occurred" message so
  internal details never leak to a client.
- Spring MVC's own built-in exceptions (unsupported method, unreadable body, no handler found,
  etc.) are funneled through `handleExceptionInternal`, which is overridden so they *also* come
  back as `ErrorResponse`, not Spring's default body.

### The `ErrorCode` system

`ErrorCode` is a small interface (`getCode(): Int`, `getMessage(): String`,
`getHexCode(): String`). `BaseErrorCode.createCode(source, type, detailCode)` packs an
`ErrorCodeSource` (`APP`/`DB`/`SECURITY`/`INTEGRATION`/`UNKNOWN`, top byte), an `ErrorCodeType`
(`VALIDATION`/`RESOURCE`/`PERMISSION`/`SYSTEM`, next byte) and a 16-bit detail code into one
stable `Int`. `StandardErrorCodes` is the canonical catalogue (`General.*`, `Database.*`,
`Security.*`, `Integration.*`, `Unknown.UnknownError`) — reuse these where they fit, or define
your own `object : ErrorCode` for service-specific codes.

**Gotcha:** the packed integer's bit layout is only meaningful *within one service*. Don't compare
raw `errorCode` values across services — that's exactly why `DownstreamErrorTranslator`
(see [HTTP client](#1-standardized-http-client)) keys off HTTP status, not the peer's `errorCode`.

For exceptions you didn't throw as a `BaseApplicationException` (e.g. a raw
`IllegalArgumentException`), `ExceptionMappingRegistry` looks up a registered `ErrorCode` by
walking the exception's superclass chain, falling back to `StandardErrorCodes.Unknown.UnknownError`.
You can register additional mappings yourself by injecting the registry and calling
`register(exceptionClass, errorCode)`.

---

## 3. Observability

**What it is.** Two auto-configurations that add structured, correlatable request logging without
any code in your controllers.

### Request MDC enrichment + "request completed" log line

`ObservabilityWebAutoConfiguration` registers `RequestObservabilityFilter` at
`Ordered.HIGHEST_PRECEDENCE + 10` — deliberately *after* Micrometer Tracing's own observation
filter and after `SecurityContextFilter` (`HIGHEST_PRECEDENCE + 5`), so `traceId`/`spanId` and
`principal.subject` are already in MDC by the time this filter's log line is written. For every
request it:

- Puts `http.method` and `http.path` into MDC for the duration of the request.
- Captures a per-thread CPU-time/allocated-bytes snapshot at request start and end (via
  `ThreadMXBean`, gated behind `common.observability.resource-metrics-enabled`), and logs one
  structured `"http request completed"` line with `http.status`, `request.durationMs`,
  `request.cpuTimeMs`, `request.allocatedBytesKb`.
- Optionally adds process-wide `system.cpuLoadPct` / `system.heapUsedPct` (gated behind
  `common.observability.system-metrics-enabled`, **off** by default — these are context for
  correlating load with slow requests, not per-request attributable, so they're off unless you
  ask).
- A value of `-1` for any of these fields means that measurement is unsupported on the current
  JVM — not an error.

### MDC propagation into `@Async` work

By default, work submitted via `@Async` runs on a different thread, which starts with an empty
MDC — you'd lose `traceId`/`principal.subject`/etc. in logs from async code.
`ObservabilityAsyncAutoConfiguration` installs an `MdcContextTaskDecorator` onto Spring Boot's
auto-configured `applicationTaskExecutor` via a `ThreadPoolTaskExecutorCustomizer`, so the
submitting thread's MDC snapshot is copied onto the worker thread for the task's duration and the
worker's previous MDC state is restored afterward.

**Gotcha:** this only reaches executors built through Boot's `ThreadPoolTaskExecutorBuilder`
(i.e. the default `applicationTaskExecutor`). A hand-built `@Bean Executor` must wire the
`TaskDecorator` in manually:

```kotlin
@Bean
fun myExecutor(taskDecorator: TaskDecorator): Executor =
  ThreadPoolTaskExecutor().apply {
    setTaskDecorator(taskDecorator)
    initialize()
  }
```

Also note: this copies already-populated MDC string values — it is **not** real OpenTelemetry
context propagation, so a span started inside the `@Async` task will not be a child of the
submitting thread's span.

### Configuration — `common.observability.*`

```yaml
common:
  observability:
    request-filter-enabled: true
    resource-metrics-enabled: true
    system-metrics-enabled: false
    async-context-propagation-enabled: true
```

Set `request-filter-enabled: false` to drop the filter entirely (e.g. a batch-only service with
no HTTP surface). Set `async-context-propagation-enabled: false` if you have your own executor
customizer and don't want this one to also apply.

---

## 4. Security context

**What it is.** A lightweight, best-effort JWT principal resolver, plus a separate, composable
authorization gate built on top of it. Read this carefully before using either for anything
security-sensitive:

> **`SecurityContextFilter` is observability-only. It is never an authorization gate.** A missing,
> unparseable, or unverifiable `Authorization` header simply means "no principal for this
> request" — the filter chain always proceeds. It exists so you can log *who* made a request and
> populate audit columns, not to protect endpoints. **`AuthorizationInterceptor`
> (below) is the real gate** — it's a separate piece that reads the principal this filter
> resolved and actually rejects requests when configured to.

### How it works

`SecurityContextAutoConfiguration` registers `SecurityContextFilter` at
`HIGHEST_PRECEDENCE + 5` (ahead of the observability filter). For each request it calls a
`JwtVerifier` to resolve a `CurrentPrincipal(subject, roles, rawToken)` from the `Authorization`
header, stores it in a `ThreadLocal` via `ThreadLocalCurrentPrincipalAccessor`, and — if resolved
— puts `principal.subject` into MDC. Application code reads it through the read-only
`CurrentPrincipalAccessor` interface:

```kotlin
@Service
class AuditLogger(private val currentPrincipalAccessor: CurrentPrincipalAccessor) {
  fun who(): String = currentPrincipalAccessor.current()?.subject ?: "system"
}
```

### Two verification modes

Controlled by `common.security.verification-mode`:

- **`jwks` (default).** `JwksJwtVerifier` fetches the JWKS from `common.security.jwk-set-uri` and
  verifies the JWT's signature itself. Keys are cached by `kid` and only refetched on an unknown
  `kid`, at most once every 5 seconds — a bogus/rotated/unreachable key set can't make this
  service hammer the IdP on every request. Expiry (`exp`) and not-before (`nbf`) are enforced as
  a side effect of real signature verification. **A principal resolved this way is trustworthy
  for authorization decisions in your own application code** — this service checked the signature
  itself.
- **`gateway`.** `GatewayTrustedJwtVerifier` trusts that an upstream gateway/IdP/service-mesh
  sidecar already verified the token, and just base64-decodes the payload segment —
  **no signature check at all.** Only use this when the service is genuinely unreachable except
  through that trusted path; the resolved principal is only as trustworthy as that network route.

```yaml
common:
  security:
    enabled: true
    verification-mode: jwks       # or: gateway
    jwk-set-uri: https://idp.example.com/.well-known/jwks.json   # required when verification-mode: jwks
    roles-claim: roles            # claim name to read roles from
```

**Gotcha:** if `verification-mode` is left at its default `jwks` and `jwk-set-uri` is not set, the
app fails to start with an explicit error telling you to either set `jwk-set-uri` or switch to
`gateway` mode — this is deliberate, not a bug.

### Supplying your own `JwtVerifier`

Both built-in verifiers back off via `@ConditionalOnMissingBean(JwtVerifier::class)`. To integrate
an Auth0/Okta SDK or a non-standard claims shape, just declare your own bean — `verification-mode`
is then ignored:

```kotlin
@Configuration
class CustomAuthConfig {
  @Bean
  fun jwtVerifier(auth0Client: Auth0Client): JwtVerifier =
    JwtVerifier { header -> auth0Client.resolvePrincipal(header) }
}
```

### Wiring it into JPA auditing (`AuditorAware`)

`CurrentPrincipalAccessor` is also how `@LastModifiedBy` on `AuditableEntity` (see
[Persistence auditing](#7-persistence-auditing)) gets populated. This repo's `microservice`
template wires it like this in
`io.github.ankushtripathi.setup.microservice.config.JpaConfig`:

```kotlin
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
class JpaConfig {
  @Bean
  fun auditorAware(accessor: CurrentPrincipalAccessor): AuditorAware<String> =
    AuditorAware { Optional.of(accessor.current()?.subject ?: "system") }
}
```

`"system"` is the fallback for requests with no resolved principal (internal jobs, unauthenticated
calls) — not a placeholder for missing wiring. Copy this pattern into any new service; the
library does **not** enable JPA auditing for you (see [Persistence auditing](#7-persistence-auditing)
for why).

### Real authorization: `AuthorizationInterceptor`

`AuthorizationAutoConfiguration` registers `AuthorizationInterceptor` as a `HandlerInterceptor` in
front of every controller. Unlike `SecurityContextFilter`, it actually rejects requests: `401`
(`UnauthorizedException`) when no principal was resolved, `403` (`ForbiddenException`) when a
principal was resolved but lacks a required role — both via the same `GlobalExceptionHandler`
every other exception in this library flows through.

Declare requirements per endpoint (method-level annotations win over class-level ones):

```kotlin
@RestController
@RequestMapping("/api/widgets")
class WidgetController(...) {
  @RequireRoles("widget:admin")           // authenticated AND carries this role
  @DeleteMapping("/{id}")
  fun delete(@PathVariable id: UUID): ResponseEntity<Void> = ...

  @Authenticated                          // any resolved principal, no role check
  @GetMapping("/{id}")
  fun get(@PathVariable id: UUID): WidgetResponse = ...

  @PermitAll                              // explicitly public, overrides any default policy
  @GetMapping("/healthz")
  fun healthz(): String = "ok"
}
```

`RequireRoles(vararg roles, matchAll = false)` accepts *any* of `roles` by default; set
`matchAll = true` to require all of them.

Endpoints carrying none of `@RequireRoles`/`@Authenticated`/`@PermitAll` fall back to
`common.security.authorization.default-policy`:

- **`permit_all` (default)** — behaves exactly as if the interceptor weren't there. Chosen as the
  shipped default so adding this library to an existing service doesn't retroactively lock down
  every endpoint it never annotated; annotate the endpoints that need protection.
- **`authenticated`** — every unannotated endpoint requires a resolved principal.
- **`deny_all`** — every unannotated endpoint is rejected; every reachable endpoint must be
  explicitly annotated. The strictest option — best for a service being hardened from scratch.

Two path-based lists apply *before* annotations and the default policy, for handlers this
interceptor can't annotate directly — actuator's endpoints are backed by synthetic handler
methods that carry no application annotations, so their access decision has to be path-based:

```yaml
common:
  security:
    authorization:
      enabled: true
      default-policy: permit_all
      permit-paths: ["/actuator/health", "/actuator/health/**", "/actuator/info"]  # open
      authenticated-paths: ["/actuator/**"]                                       # needs a principal
```

With those defaults, `/actuator/health` and `/actuator/info` stay open (orchestrators need to
probe them without a token) while every other actuator endpoint (e.g. `/actuator/metrics`)
requires a resolved principal — an explicit decision, not an inherited default.

**Independently toggleable from `common.security.enabled`.** Turning off security-context
resolution (`common.security.enabled: false`) doesn't turn off this interceptor — it just means
`CurrentPrincipalAccessor.current()` is always `null`, so anything requiring authentication here
will always reject. Services that intentionally skip both (e.g. fully internal, mesh-authenticated
services) should also set `common.security.authorization.enabled: false`, or keep
`default-policy: permit_all` with no annotated endpoints.

---

## 5. API contracts

**What it is.** Small, shared shapes so every resource's response and pagination format looks the
same across services, plus a compile-time-enforced mapping contract.

### `BaseResponse`

Every outbound response DTO extends this to carry the audit metadata fields consistently:

```kotlin
abstract class BaseResponse(
  open val id: UUID,
  open val createdAt: Instant,
  open val updatedAt: Instant,
  open val updatedBy: String?,
)
```

```kotlin
data class OrderResponse(
  override val id: UUID,
  override val createdAt: Instant,
  override val updatedAt: Instant,
  override val updatedBy: String?,
  val status: OrderStatus,
  val total: BigDecimal,
) : BaseResponse(id, createdAt, updatedAt, updatedBy)
```

### `PagedResponse<T>` and `.of()`

The standard wire shape for a paginated list endpoint, constrained to `T : BaseResponse`:

```kotlin
data class PagedResponse<T : BaseResponse>(
  val content: List<T>,
  val page: Int,
  val size: Int,
  val totalElements: Long,
  val totalPages: Int,
  val hasNext: Boolean,
)
```

Build one from a Spring Data `Page<E>` with the `of()` factory:

```kotlin
fun listOrders(pageable: Pageable): PagedResponse<OrderResponse> =
  PagedResponse.of(orderRepository.findAll(pageable), ::toResponse)
```

### `ResourceMapper<D, E, Req, Res>`

An abstract base every resource's mapper implements, so translation between domain object,
persistence entity, and API request/response is always structured the same way:

```kotlin
abstract class ResourceMapper<D, E : AuditableEntity, Req, Res : BaseResponse> {
  abstract fun toEntity(domain: D): E
  abstract fun toDomain(entity: E): D
  abstract fun toDomain(request: Req): D
  abstract fun toResponse(entity: E): Res   // takes the entity, not the domain object — id/createdAt/
                                             // updatedAt/updatedBy live on AuditableEntity, not the domain object
  fun toPagedResponse(page: Page<E>): PagedResponse<Res> = PagedResponse.of(page, ::toResponse)
}
```

```kotlin
@Component
class OrderMapper : ResourceMapper<Order, OrderEntity, OrderRequest, OrderResponse>() {
  override fun toEntity(domain: Order): OrderEntity = OrderEntity(status = domain.status, total = domain.total)
  override fun toDomain(entity: OrderEntity): Order = Order(status = entity.status, total = entity.total)
  override fun toDomain(request: OrderRequest): Order = Order(status = OrderStatus.NEW, total = request.total)
  override fun toResponse(entity: OrderEntity): OrderResponse =
    OrderResponse(entity.id!!, entity.createdAt!!, entity.updatedAt!!, entity.updatedBy, entity.status, entity.total)
}
```

Keeping this off the entity itself keeps persistence decoupled from the API shape — one entity
isn't locked to exactly one response shape.

### `PaginationAutoConfiguration`

Spring Data's own default max page size is 2000 (`spring.data.web.pageable.max-page-size`). This
library tightens that default via `PageableHandlerMethodArgumentResolverCustomizer` (a supported
extension point, not a competing resolver) so an unbounded `?size=999999` request can't be used to
pull an entire table:

```yaml
common:
  contract:
    pagination:
      max-page-size: 100   # default; override per service if needed
```

A `Pageable`-bound controller parameter that requests more than this is silently capped, not
rejected.

---

## 6. OpenAPI

**What it is.** Zero-config Swagger UI consistency. `OpenApiAutoConfiguration` only activates when
`springdoc-openapi` is on the classpath (`@ConditionalOnClass(OpenAPI::class)`) — nothing to turn
on beyond adding the dependency:

```kotlin
dependencies {
  implementation(libs.springdoc.openapi.starter.webmvc.ui)
}
```

Once present, `CommonOpenApiCustomizer` registers, once per service:

- A `bearerAuth` HTTP security scheme (`scheme: bearer`, `bearerFormat: JWT`) — so Swagger UI gets
  an "Authorize" button without every service redefining the scheme.
- A reusable `ErrorResponse` component schema, generated from this library's own
  `ErrorResponse` class — so error bodies documented in your OpenAPI spec match what
  `GlobalExceptionHandler` actually returns.

It never overwrites a scheme or schema you've already registered under the same name yourself,
and it deliberately does **not** stamp default per-status responses onto every operation — the
library has no way to know which status codes any given endpoint can actually return, so that's
left to you (e.g. via `@ApiResponse` annotations referencing `#/components/schemas/ErrorResponse`).

---

## 7. Persistence auditing

**What it is.** `AuditableEntity` is the `@MappedSuperclass` every resource's JPA entity extends:

```kotlin
@MappedSuperclass
@EntityListeners(AuditingEntityListener::class)
abstract class AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.UUID)
  var id: UUID? = null

  @CreatedDate @Column(nullable = false, updatable = false)
  var createdAt: Instant? = null

  @LastModifiedDate @Column(nullable = false)
  var updatedAt: Instant? = null

  @LastModifiedBy
  var updatedBy: String? = null

  @Version
  var version: Long? = null
}
```

```kotlin
@Entity
@Table(name = "orders")
class OrderEntity(
  @Enumerated(EnumType.STRING) var status: OrderStatus,
  var total: BigDecimal,
) : AuditableEntity()
```

You get: a UUID primary key generated by the database, `createdAt`/`updatedAt` timestamps managed
by Spring Data JPA, `updatedBy` populated from an `AuditorAware<String>`, and optimistic locking
via `@Version`.

**What common-library deliberately does *not* do:** it does not call `@EnableJpaAuditing` and
does not register an `AuditorAware` bean itself. Auditing infrastructure (`@EnableJpaAuditing`)
is inherently application-scoped — this library has no opinion on *your* transaction manager or
`EntityManagerFactory` setup — so every consuming service must enable it explicitly, exactly as
shown in [Security context → Wiring it into JPA auditing](#wiring-it-into-jpa-auditing-auditorware):

```kotlin
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
class JpaConfig {
  @Bean
  fun auditorAware(accessor: CurrentPrincipalAccessor): AuditorAware<String> =
    AuditorAware { Optional.of(accessor.current()?.subject ?: "system") }
}
```

**Gotcha:** skip this `@Configuration` class and `createdAt`/`updatedAt`/`updatedBy` will silently
stay `null` on every entity — there's no startup error, since `AuditableEntity` has no dependency
on auditing actually being enabled.

---

## 8. Validation

**What it is.** Two custom Jakarta Bean Validation constraints, plus a validation-group pattern
for reusing one request DTO across an entire resource's CRUD operations with different rules per
operation.

### `@AnyNotNull`

Class-level constraint: passes if *at least one* of the named fields is non-null (and, for
strings, non-blank):

```kotlin
@AnyNotNull(fields = ["email", "phone"], message = "Provide at least an email or a phone number")
data class ContactRequest(val email: String?, val phone: String?)
```

### `@PhoneNumber`

Field-level constraint, simple E.164-style format (`^\+?[0-9]{7,15}$`); `null` is always valid —
pair it with `@NotNull`/`@NotBlank` if the field is required:

```kotlin
data class ContactRequest(
  @field:PhoneNumber
  val phone: String?,
)
```

### Validation groups: one DTO, per-operation rules

`OnCreateValidationGroup`, `OnUpdateValidationGroup`, `OnDeleteValidationGroup`,
`OnQueryValidationGroup` are marker interfaces (each extends `jakarta.validation.groups.Default`)
that let one Request DTO enforce different constraints depending on which operation it's used for
— e.g. an id is required to update but forbidden/irrelevant to create.

```kotlin
data class OrderRequest(
  @field:Null(groups = [OnCreateValidationGroup::class])
  @field:NotNull(groups = [OnUpdateValidationGroup::class])
  val id: UUID?,

  @field:NotNull
  val total: BigDecimal?,
)
```

```kotlin
@RestController
@RequestMapping("/orders")
class OrderController(private val orderService: OrderService) {
  @PostMapping
  fun create(@Validated(OnCreateValidationGroup::class) @RequestBody request: OrderRequest): OrderResponse =
    orderService.create(request)

  @PutMapping("/{id}")
  fun update(
    @PathVariable id: UUID,
    @Validated(OnUpdateValidationGroup::class) @RequestBody request: OrderRequest,
  ): OrderResponse = orderService.update(id, request)
}
```

Because each marker extends `Default`, constraints with no explicit `groups` (the implicit
`Default` group) still run alongside the operation-specific group — you don't have to tag every
field with a group, only the ones that differ per operation.

Any `ConstraintViolationException`/`MethodArgumentNotValidException` these produce is caught by
`GlobalExceptionHandler` automatically (see [Exception handling](#2-exception-handling)) and
turned into a 400 `ErrorResponse` with per-field messages in `details` — no extra wiring needed.

---

## Quick reference: `common.*` properties

| Property | Default | Purpose |
|---|---|---|
| `common.client.connect-timeout-millis` | `3000` | Outbound HTTP connect timeout |
| `common.client.read-timeout-millis` | `5000` | Outbound HTTP read timeout |
| `common.client.resilience.retryable-methods` | `[GET, PUT, DELETE]` | Methods eligible for retry |
| `common.client.resilience.retry-max-attempts` | `3` | Max attempts per call |
| `common.client.resilience.retry-wait-duration-millis` | `200` | Wait between retry attempts |
| `common.client.resilience.circuit-breaker-failure-rate-threshold` | `50.0` | % failures to open breaker |
| `common.client.resilience.circuit-breaker-sliding-window-size` | `20` | Calls tracked per breaker window |
| `common.client.resilience.circuit-breaker-wait-duration-in-open-state-seconds` | `30` | Time breaker stays open |
| `common.client.resilience.bulkhead-max-concurrent-calls` | `25` | Max concurrent calls per downstream host |
| `common.client.logging.header-allowlist` | `[]` | Header names allowed in HTTP client logs (`Authorization`/`Cookie`/etc. always excluded) |
| `common.client.auth-propagation.trusted-hosts` | `[]` | Hosts allowed to receive the forwarded bearer token |
| `common.observability.request-filter-enabled` | `true` | Enable request MDC/log filter |
| `common.observability.resource-metrics-enabled` | `true` | Enable per-request CPU/allocation deltas |
| `common.observability.system-metrics-enabled` | `false` | Enable process-wide CPU/heap % in request log |
| `common.observability.async-context-propagation-enabled` | `true` | Enable MDC propagation into `@Async` work |
| `common.security.enabled` | `true` | Enable the security-context filter |
| `common.security.verification-mode` | `jwks` | `jwks` (verify signature locally) or `gateway` (trust upstream) |
| `common.security.jwk-set-uri` | `null` | JWKS endpoint; required when `verification-mode: jwks` |
| `common.security.roles-claim` | `roles` | JWT claim name to read roles from |
| `common.security.authorization.enabled` | `true` | Enable `AuthorizationInterceptor` (independent of `common.security.enabled`) |
| `common.security.authorization.default-policy` | `permit_all` | `permit_all`, `authenticated`, or `deny_all` for unannotated endpoints |
| `common.security.authorization.permit-paths` | `[/actuator/health, /actuator/health/**, /actuator/info]` | Paths that bypass the gate entirely |
| `common.security.authorization.authenticated-paths` | `[/actuator/**]` | Paths that require a principal regardless of annotations/default-policy |
| `common.contract.pagination.max-page-size` | `100` | Max page size accepted on any `Pageable` param |

`ObservabilityAsyncAutoConfiguration`, `SecurityContextAutoConfiguration`, and
`ClientAutoConfiguration`'s beans are additionally gated by `@ConditionalOnClass`, so on a
classpath without Resilience4j/Servlet/etc. the relevant auto-configuration simply doesn't
activate — no property needed to turn it off.

---

## How to override a default

Every default bean in this library backs off if you declare your own bean of the same type
(`@ConditionalOnMissingBean`), and every default value is one YAML key away from being changed.

**Change a property:**

```yaml
common:
  client:
    resilience:
      retry-max-attempts: 5
    auth-propagation:
      trusted-hosts: [inventory-service]
  observability:
    system-metrics-enabled: true
  security:
    verification-mode: gateway
```

**Supply your own `JwtVerifier`** (bypasses both `jwks` and `gateway` modes entirely):

```kotlin
@Configuration
class CustomAuthConfig {
  @Bean
  fun jwtVerifier(): JwtVerifier = JwtVerifier { header -> myCustomResolution(header) }
}
```

**Supply your own resilience registries** (e.g. different failure-rate thresholds per downstream,
computed at runtime) — declare a `CircuitBreakerRegistry`/`BulkheadRegistry`/`RetryRegistry` bean
and the library's defaults back off automatically:

```kotlin
@Bean
fun clientCircuitBreakerRegistry(): CircuitBreakerRegistry =
  CircuitBreakerRegistry.of(CircuitBreakerConfig.custom().failureRateThreshold(30f).build())
```

**Disable a whole feature** by removing its trigger dependency (e.g. drop
`springdoc-openapi-starter-webmvc-ui` to disable [OpenAPI](#6-openapi) entirely — the
`@ConditionalOnClass` check simply fails), or via a matching property
(`common.observability.request-filter-enabled: false`, `common.security.enabled: false`).

**Add your own `ExceptionMappingRegistry` entries** instead of replacing the whole handler:

```kotlin
@Configuration
class ErrorMappingConfig(registry: ExceptionMappingRegistry) {
  init {
    registry.register(MyThirdPartySdkException::class.java, StandardErrorCodes.Integration.ApiError)
  }
}
```
