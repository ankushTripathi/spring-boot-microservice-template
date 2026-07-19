# Testing REST resources with `common-test`

`common-test` is the template's shared integration/E2E test kit. It gives every service built
from this template (starting with `microservice`) a base class that boots the real Spring
context over a real HTTP port against a real Postgres, a fluent DSL for making requests and
asserting on responses without exception-catching boilerplate, JWT minting for auth, a stub
downstream HTTP host for resilience testing, and a couple of small DSLs for readability
(`Scenario`) and contract checking (`ContractAssertions`).

This guide shows you how to actually write tests with it. For an exhaustive class-by-class
reference, read the KDoc in `code/common-test/src/main/kotlin` — it's the source of truth these
examples are pulled from.

## 1. Setup

Add one line to your service module's `build.gradle.kts`:

```kotlin
dependencies {
  testImplementation(project(":common-test"))
}
```

That's it. `common-test`'s own `build.gradle.kts` deliberately declares almost everything —
JUnit 5, AssertJ, Spring Boot Test, Testcontainers + the Postgres module, `jjwt`, OkHttp
MockWebServer — as `api`, not `implementation`:

```kotlin
dependencies {
  api(project(":common-library"))
  api(libs.junit.api)
  runtimeOnly(libs.junit.engine)
  api(libs.assertj.core)
  api("org.springframework.boot:spring-boot-starter-web")
  api(libs.spring.boot.test)
  api(libs.spring.boot.testcontainers)
  api(libs.testcontainers.junit.jupiter)
  api(libs.testcontainers.postgresql)
  api(libs.jjwt.api)
  api(libs.okhttp.mockwebserver)
  // ...
}
```

The whole point of the module is that a consumer needs no other test dependency declared,
anywhere, ever. One `testImplementation(project(":common-test"))` line transitively brings
everything you need to extend `BaseIntegrationTest`, use `RestApiTestDsl`, mint JWTs, and stub a
downstream host. If you find yourself adding `testImplementation("org.testcontainers:...")` or
similar directly to a consuming service, that's a sign it belongs in `common-test` instead.

## 2. Writing your first E2E test

Extend `BaseIntegrationTest` and use the `restApi` field it exposes:

```kotlin
class WidgetCrudE2ETest : BaseIntegrationTest() {
  @Test
  fun `creates and fetches a widget`() {
    val created =
      restApi.post("/api/widgets", WidgetRequest(name = "crud-widget", quantity = 3))
        .asUser("alice")
        .execute()
    assertThat(created.status).isEqualTo(HttpStatus.CREATED)

    val id = created.body<WidgetResponse>().id
    val fetched = restApi.get("/api/widgets/{id}", id).asUser("alice").execute()

    assertThat(fetched.status).isEqualTo(HttpStatus.OK)
    assertThat(fetched.body<WidgetResponse>().name).isEqualTo("crud-widget")
  }
}
```

A few things happen for you automatically, with zero per-class setup:

- **`@SpringBootTest(webEnvironment = RANDOM_PORT)`** boots the full application on a real port.
  `restApi` (a `RestApiTestDsl`) is wired to `http://localhost:<port>`, so `.execute()` makes a
  genuine HTTP call — this is what lets a single test exercise routing, JSON (de)serialization,
  bean validation, JPA auditing (`AuditableEntity`'s auditor is only populated during a live
  servlet request), and exception-to-JSON mapping all in one pass, the way unit/slice tests can't.
- **A singleton `postgres:16-alpine` Testcontainers container** is started once for the whole
  test JVM and registered via `@ServiceConnection` — you never configure a datasource URL
  yourself.
- **A singleton `JwtIssuerStub`** (a MockWebServer serving a JWKS document) is started the same
  way and wired to `common.security.jwk-set-uri` via `@DynamicPropertySource`. This is what lets
  `.asUser(..., signed = true)` (the default) mint a token your running service can actually
  verify end to end.
- **Every table is truncated after each test** (`@AfterEach`, `TRUNCATE ... RESTART IDENTITY
  CASCADE` on every table except `flyway_schema_history`). `@Transactional` test rollback doesn't
  work here: the HTTP call in `.execute()` runs on the embedded server's own thread with its own
  transaction, which never joins whatever transaction (if any) wraps your test method — so the
  base class truncates instead. Practically: **every test starts with an empty database**, and
  primary keys/sequences reset too (`RESTART IDENTITY`), so don't hardcode IDs across tests, and
  don't assume row counts from a previous test are still there.

No `@Test` method needs to configure any of this — just extend `BaseIntegrationTest` and call
`restApi`.

## 3. Authenticating requests

`RequestBuilder.asUser(subject, roles, signed)` sets the `Authorization: Bearer <jwt>` header:

```kotlin
restApi.post("/api/widgets", WidgetRequest(name = "audit-widget", quantity = 1))
  .asUser("alice")
  .execute()
```

- **`signed = true` (the default)** mints a real RS256-signed token via `JwtTestTokenFactory`,
  verifiable against the `JwtIssuerStub`'s JWKS endpoint the base class already wired up. This is
  what you want for almost every test: it exercises the real `JwksJwtVerifier` path
  (`common.security.verification-mode: jwks`, the default), and the resolved principal's subject
  is trustworthy the same way it would be against a real IdP.
- **`signed = false`** mints a structurally valid 3-segment JWT whose signature is garbage —
  useful for proving what happens when a token *can't* be verified. `SecurityContextFilter` fails
  open either way (an unverifiable token never blocks the request, only observability is
  affected), but no principal is resolved for it. `WidgetAuditTrailE2ETest` uses this to prove
  the audit trail doesn't trust an unverified subject claim:

```kotlin
@Test
fun `does not attribute the audit trail to a token it can't verify`() {
  val created =
    restApi.post("/api/widgets", WidgetRequest(name = "audit-widget-unverified", quantity = 1))
      .asUser("carol", signed = false)
      .execute()

  // SecurityContextFilter fails open - a token JwksJwtVerifier can't verify still isn't blocked -
  // but no principal is resolved for it, so JpaConfig's auditorAware falls back to "system"
  // rather than trusting the claimed (unverified) subject.
  assertThat(created.status).isEqualTo(HttpStatus.CREATED)
  assertThat(created.body<WidgetResponse>().updatedBy).isEqualTo("system")
}
```

**Roles** are passed as the second argument (`roles: Set<String>`, default empty) and land in the
JWT's `roles` claim (configurable via `common.security.rolesClaim`), which gets resolved onto
`CurrentPrincipal.roles`. Note that `SecurityContextFilter` itself is observability-only — it
never gates a request by role. If *your* resource adds its own role check (a `@PreAuthorize`, or
reading `CurrentPrincipal.roles` in a service method), test it by minting tokens with different
role sets and asserting on the resulting status:

```kotlin
restApi.post("/api/widgets", someAdminOnlyRequest).asUser("alice", setOf("ADMIN")).execute()
restApi.post("/api/widgets", someAdminOnlyRequest).asUser("bob", setOf("VIEWER")).execute()
```

**Testing gateway-trust mode**: if a service sets `common.security.verification-mode: gateway`
(trusting an upstream gateway/IdP already verified the token, per
`GatewayTrustedJwtVerifier`), point a `@TestPropertySource`/`@DynamicPropertySource` override at
that mode for the test class and use `.asUser(subject, roles, signed = false)` — an unsigned
token is exactly what `GatewayTrustedJwtVerifier` expects to parse (claims only, no signature
check), so it's the right shape to exercise that mode, unlike the JWKS-verified default.

## 4. Asserting error responses and pagination

`ContractAssertions` gives you two extension functions on `ApiResponse` so you don't have to
hand-roll shape assertions for every error/paged response.

**Error responses** — `assertErrorResponseShape` checks status, and that `message`/`path`/
`errorCodeHex` are populated, optionally pinning the exact error code:

```kotlin
@Test
fun `returns 404 with an ErrorResponse body for an unknown widget id`() {
  val response = restApi.get("/api/widgets/{id}", UUID.randomUUID()).asUser("alice").execute()
  response.assertErrorResponseShape(
    HttpStatus.NOT_FOUND,
    StandardErrorCodes.General.ResourceNotFound.getHexCode(),
  )
}
```

For field-level validation errors, fall back to `errorResponse().details` directly:

```kotlin
@Test
fun `returns 400 with field-level details for a blank name`() {
  val response =
    restApi.post("/api/widgets", WidgetRequest(name = "", quantity = 1)).asUser("alice").execute()
  response.assertErrorResponseShape(
    HttpStatus.BAD_REQUEST,
    StandardErrorCodes.General.ValidationError.getHexCode(),
  )
  @Suppress("UNCHECKED_CAST")
  val details = response.errorResponse().details as Map<String, Any?>
  assertThat(details).containsKey("name")
}
```

**Paginated responses** — `assertPagedResponseShape<T>()` checks the invariants (`content.size
<= totalElements`, `hasNext` matches `page`/`totalPages`), optionally pinning the expected page
and size:

```kotlin
@Test
fun `lists a created widget in the paginated results`() {
  restApi.post("/api/widgets", WidgetRequest(name = "crud-widget-pagination", quantity = 1))
    .asUser("alice")
    .execute()

  restApi.get("/api/widgets").asUser("alice").execute().assertPagedResponseShape<WidgetResponse>()
}
```

Because `ApiResponse` never throws on a 4xx/5xx status (`RequestBuilder.execute()` always returns
one), you don't need `assertThrows`/try-catch around error-path calls — just call `.execute()`
and assert on the returned `status`/`errorResponse()` directly.

## 5. Testing downstream/resilience behavior

If your resource calls another HTTP service through `common.client`, use `DownstreamStubExtension`
to stand in for that downstream host. It starts a fresh `MockWebServer` per test method:

```kotlin
class DownstreamClientE2ETest : BaseIntegrationTest() {
  @RegisterExtension
  val downstream = DownstreamStubExtension()

  @Test
  fun `retries a connection failure on a safe method and eventually succeeds`() {
    downstream.enqueueFailuresThenSuccess(2, mapOf("ok" to true))

    val response =
      restApi.get("/_test/proxy?downstreamBaseUrl={base}", downstream.baseUrl())
        .asUser("dave")
        .execute()

    assertThat(response.status).isEqualTo(HttpStatus.OK)
  }
}
```

**Use `enqueueConnectionFailure()` (or `enqueueFailuresThenSuccess`), not
`enqueueError(status, ...)`, to test retry/circuit-breaker behavior.**
`ResilienceClientHttpRequestInterceptor` only feeds Resilience4j a failure when the outbound call
itself throws — an HTTP error *status* (4xx/5xx) is just a normal, non-throwing response as far
as that interceptor is concerned; status-code-to-exception translation happens later. So a
simulated downstream outage must be a real connection-level I/O failure:

```kotlin
@Test
fun `opens the circuit breaker after sustained failures and short-circuits calls`() {
  repeat(40) { downstream.enqueueConnectionFailure() }

  val responses =
    (1..10).map {
      restApi.get("/_test/proxy?downstreamBaseUrl={base}", downstream.baseUrl())
        .asUser("dave")
        .execute()
    }

  assertThat(responses).allMatch { it.status.is5xxServerError }
  assertThat(downstream.requestCount()).isLessThan(10 * 3) // fewer calls reached the stub than attempts * retries
}
```

If you're overriding resilience thresholds so the scenario converges in a handful of calls
instead of dozens, do it with `@TestPropertySource` on the test class, e.g.:

```kotlin
@TestPropertySource(
  properties = [
    "common.client.resilience.circuit-breaker-sliding-window-size=4",
    "common.client.resilience.circuit-breaker-failure-rate-threshold=50",
    "common.client.resilience.retry-max-attempts=3",
    "common.client.resilience.retry-wait-duration-millis=50",
  ],
)
class DownstreamClientE2ETest : BaseIntegrationTest() { /* ... */ }
```

Use `enqueueError(status, errorResponse)` instead when you want to test **error translation** —
that a downstream `ErrorResponse` body comes back mapped to the right local exception/status,
not resilience behavior:

```kotlin
@Test
fun `translates a downstream ErrorResponse body into the matching local exception and status`() {
  downstream.enqueueError(
    HttpStatus.NOT_FOUND.value(),
    ErrorResponse(errorCode = 0, errorCodeHex = "0x0", message = "widget not found upstream", path = "/upstream/widgets/1"),
  )

  val response =
    restApi.get("/_test/proxy?downstreamBaseUrl={base}", downstream.baseUrl())
      .asUser("dave")
      .execute()

  assertThat(response.status).isEqualTo(HttpStatus.NOT_FOUND)
  assertThat(response.errorResponse().message).isEqualTo("widget not found upstream")
}
```

Other handy assertions: `downstream.takenRequestAuthorizationHeader()` to confirm the inbound
bearer token was propagated to a trusted downstream host, and `downstream.requestCount()` to
assert how many requests actually reached the stub.

## 6. Writing readable multi-step tests with `Scenario`

`Scenario` is a thin given/`whenCalling`/then wrapper over `RestApiTestDsl` (exposed as `api`
inside the block). It doesn't add new request-building or assertion power — it threads state
between steps via `capture`/`recall`, and logs each step's description on failure, which makes a
multi-call test read like a spec and gives you a breadcrumb straight to the failing step:

```kotlin
scenario(restApi) {
  given("a new widget is created") {
    val response =
      api.post("/api/widgets", WidgetRequest(name = "crud-widget", quantity = 3))
        .asUser("alice")
        .execute()
    assertThat(response.status).isEqualTo(HttpStatus.CREATED)
    capture("widgetId", response.body<WidgetResponse>().id)
  }
  whenCalling("it is fetched by id") {
    val id = recall<UUID>("widgetId")
    capture("fetchResponse", api.get("/api/widgets/{id}", id).asUser("alice").execute())
  }
  then("the response matches what was created") {
    val response = recall<ApiResponse>("fetchResponse")
    assertThat(response.status).isEqualTo(HttpStatus.OK)
    assertThat(response.body<WidgetResponse>().name).isEqualTo("crud-widget")
  }
}
```

**When it's worth it:** once a test needs to create something, then act on it in a later call
using data returned from the first (an id, an `updatedAt` timestamp to compare against), `capture`/
`recall` beats a pile of local `val`s, especially once there are three or more calls and you want
the failure log to say which named step broke. `WidgetAuditTrailE2ETest`'s "bob updates the same
widget after alice creates it, and audit fields shift accordingly" is a good example of that
shape.

**When to skip it:** a single-call test, or a two-call test where a local `val` reads just as
clearly, doesn't need the ceremony. Every test in `WidgetExceptionMappingE2ETest`'s single-request
cases (unknown id → 404, blank name → 400, duplicate name → 409) just calls `restApi` directly:

```kotlin
@Test
fun `returns 404 with an ErrorResponse body for an unknown widget id`() {
  val response = restApi.get("/api/widgets/{id}", UUID.randomUUID()).asUser("alice").execute()
  response.assertErrorResponseShape(HttpStatus.NOT_FOUND, StandardErrorCodes.General.ResourceNotFound.getHexCode())
}
```

Reach for `Scenario` when the narrative ("given ... when ... then ...") clarifies the test; don't
reach for it just because it's available.

## 7. Verifying your OpenAPI contract

`assertOpenApiContract(restApi)` hits `/v3/api-docs` on the running app and asserts the shared
contract is actually published: a `bearerAuth` security scheme (`http`/`bearer`/`JWT`) and an
`ErrorResponse` schema under `components.schemas`. Add your own assertions alongside it for the
paths your resource should expose:

```kotlin
class WidgetOpenApiContractE2ETest : BaseIntegrationTest() {
  @Test
  fun `publishes the bearerAuth scheme, ErrorResponse schema, and widget paths`() {
    assertOpenApiContract(restApi)

    val schema = restApi.get("/v3/api-docs").execute().body<Map<String, Any?>>()
    @Suppress("UNCHECKED_CAST")
    val paths = schema["paths"] as? Map<String, Any?> ?: error("OpenAPI schema missing 'paths'")
    assertThat(paths).containsKey("/api/widgets")
    assertThat(paths).containsKey("/api/widgets/{id}")
  }
}
```

Add one of these per resource so a change that accidentally drops security metadata, breaks
schema generation, or removes a path is caught in CI rather than at integration time with a real
gateway/client.

## 8. Common pitfalls

- **Table truncation is global, not scoped to "your" tables.** `BaseIntegrationTest.cleanDatabase()`
  truncates *every* table in the `public` schema except `flyway_schema_history` after each test —
  including ones other resources own. This means: don't rely on data created in one `@Test`
  surviving into another (each test starts from empty), and don't assume ids/sequence values are
  stable across tests (`RESTART IDENTITY` resets them every time).
- **`signed` vs `unsigned` is not "valid vs invalid JWT" — it's "verifiable vs claims-only."**
  Both produce a well-formed-looking bearer token; `SecurityContextFilter` fails open for either
  in the default `jwks` verification mode; the only difference is whether a principal gets
  resolved at all. If a test that expects `updatedBy`/an authorization branch to reflect a
  specific user is failing with `"system"` or `null` instead, check whether you meant `asUser(...,
  signed = true)` (the default) and accidentally passed `signed = false`.
- **The Postgres container and JWKS stub are process-wide singletons, started once, never
  stopped between test classes.** They're deliberately not annotated `@Container` — that would
  tie their lifecycle to whichever test class JUnit happens to instantiate first, stopping the
  container in that class's `afterAll` and breaking every other test class in the same JVM run
  that runs after it. Don't add your own `@Container`-annotated Postgres/JWKS stub in a subclass
  "just for this test" — you'll get a second container and lose the shared JWKS wiring
  `BaseIntegrationTest` already set up. If you need different security config (e.g. gateway-trust
  mode), override properties with `@TestPropertySource`/`@DynamicPropertySource` on your test
  class instead of standing up a second container.
- **`enqueueError` won't trigger retry/circuit-breaker behavior.** It's a normal HTTP response as
  far as the resilience interceptor is concerned. Use `enqueueConnectionFailure()` or
  `enqueueFailuresThenSuccess(...)` for anything exercising retries or the circuit breaker; save
  `enqueueError` for error-translation assertions.
- **`DownstreamStubExtension` gives you a fresh server per test method** (started `beforeEach`,
  shut down `afterEach`) — queued responses never leak between tests, but that also means you
  must `enqueue*` inside the test itself (or a `@BeforeEach` in your class), not in a
  constructor/companion object.
- **`ApiResponse` never throws.** If a test seems to "hang" on an assertion instead of failing
  fast, check you're asserting on `response.status`/`response.errorResponse()` rather than
  wrapping `.execute()` in a try-catch that will never trigger.
