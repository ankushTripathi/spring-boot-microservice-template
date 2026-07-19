package io.github.ankushtripathi.commontest.integration

import javax.sql.DataSource

import org.junit.jupiter.api.AfterEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.PostgreSQLContainer

import io.github.ankushtripathi.commontest.rest.RestApiTestDsl
import io.github.ankushtripathi.commontest.stub.JwtIssuerStub

private const val POSTGRES_IMAGE = "postgres:16-alpine"
private const val FLYWAY_HISTORY_TABLE = "flyway_schema_history"

/**
 * Base class for E2E tests that need a real running application over real HTTP against a real
 * database - the only way to exercise `AuditableEntity`'s auditor wiring (populated only during a
 * live servlet request), exception-to-JSON mapping, and pagination together, end to end.
 *
 * The Postgres container uses Testcontainers' documented "singleton container" pattern:
 * deliberately **not** annotated `@Container` - that annotation ties start/stop to whichever
 * JUnit test class happens to own it, which stops the container in that class's `afterAll` and
 * breaks every other subclass sharing this static field. Instead it's started eagerly right here,
 * once for the whole test JVM, and left running (Ryuk reaps it at JVM exit).
 *
 * Because the container (and therefore its data) outlives every test, isolation can't come from
 * Testcontainers itself. `@Transactional` rollback-per-test doesn't work either: a real HTTP
 * request made via [restApi] executes on a separate server thread with its own transaction, never
 * joining whatever transaction wraps the test method. So every table is truncated after each test
 * instead - generic to any table a consuming microservice adds, not just this one's.
 *
 * [jwtIssuer] is a [JwtIssuerStub] started the same way, wired to `common.security.jwk-set-uri` via
 * [registerJwksUri] - it lets every subclass's [restApi] calls using
 * `.asUser(subject, roles, signed = true)` verify against a real JWKS end to end, without any
 * per-test-class setup.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class BaseIntegrationTest {
  @LocalServerPort
  private var port: Int = 0

  @Autowired
  private lateinit var dataSource: DataSource

  protected val restApi: RestApiTestDsl by lazy { RestApiTestDsl("http://localhost:$port") }

  @AfterEach
  fun cleanDatabase() {
    dataSource.connection.use { connection ->
      val tableNames =
        connection.metaData.getTables(null, "public", "%", arrayOf("TABLE")).use { rs ->
          buildList {
            while (rs.next()) add(rs.getString("TABLE_NAME"))
          }
        }
      val truncatable =
        tableNames.filterNot {
          it.equals(
            FLYWAY_HISTORY_TABLE,
            ignoreCase = true,
          )
        }
      if (truncatable.isEmpty()) return
      connection.createStatement().use { statement ->
        val quoted = truncatable.joinToString(", ") { "\"$it\"" }
        statement.execute("TRUNCATE TABLE $quoted RESTART IDENTITY CASCADE")
      }
    }
  }

  /**
   * Holds the singleton Postgres container and JWKS stub shared by every subclass; see the class
   * doc above.
   */
  companion object {
    @JvmStatic
    @ServiceConnection
    val postgres: PostgreSQLContainer<Nothing> = PostgreSQLContainer(POSTGRES_IMAGE)

    @JvmStatic
    private val jwtIssuer: JwtIssuerStub = JwtIssuerStub()

    init {
      postgres.start()
      jwtIssuer.start()
    }

    @JvmStatic
    @DynamicPropertySource
    fun registerJwksUri(registry: DynamicPropertyRegistry) {
      registry.add("common.security.jwk-set-uri") { jwtIssuer.jwkSetUri() }
    }
  }
}
