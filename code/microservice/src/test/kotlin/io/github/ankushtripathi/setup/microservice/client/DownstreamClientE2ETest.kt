package io.github.ankushtripathi.setup.microservice.client

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource

import io.github.ankushtripathi.common.exception.model.ErrorResponse
import io.github.ankushtripathi.commontest.integration.BaseIntegrationTest
import io.github.ankushtripathi.commontest.stub.DownstreamStubExtension

private const val RETRY_MAX_ATTEMPTS = 3
private const val CIRCUIT_BREAKER_ATTEMPTS = 10
private const val QUEUED_FAILURE_RESPONSES = 40

/**
 * Exercises `common.client`'s resilience/auth-propagation/downstream-error-translation behavior
 * end to end, via [io.github.ankushtripathi.setup.microservice.controller.DownstreamProxyTestController]
 * proxying to a [DownstreamStubExtension]-backed stub host. Resilience windows/thresholds are
 * overridden small so these scenarios don't need dozens of calls to converge.
 */
@TestPropertySource(
  properties = [
    "common.client.resilience.circuit-breaker-sliding-window-size=4",
    "common.client.resilience.circuit-breaker-failure-rate-threshold=50",
    "common.client.resilience.circuit-breaker-wait-duration-in-open-state-seconds=1",
    "common.client.resilience.retry-max-attempts=$RETRY_MAX_ATTEMPTS",
    "common.client.resilience.retry-wait-duration-millis=50",
    "common.client.auth-propagation.trusted-hosts=localhost",
  ],
)
class DownstreamClientE2ETest : BaseIntegrationTest() {
  @RegisterExtension
  val downstream = DownstreamStubExtension()

  @Test
  fun `retries a connection failure on a safe method and eventually succeeds`() {
    // ResilienceClientHttpRequestInterceptor only feeds resilience4j a failure when the
    // outbound call itself throws - an HTTP error *status* is a normal, non-throwing
    // response as far as that interceptor is concerned. A real connection-level failure is
    // needed to exercise retry - see DownstreamStub.enqueueConnectionFailure.
    downstream.enqueueFailuresThenSuccess(2, mapOf("ok" to true))

    val response =
      restApi.get("/_test/proxy?downstreamBaseUrl={base}", downstream.baseUrl())
        .asUser("dave")
        .execute()

    assertThat(response.status).isEqualTo(HttpStatus.OK)
  }

  @Test
  fun `opens the circuit breaker after sustained failures and short-circuits calls`() {
    repeat(QUEUED_FAILURE_RESPONSES) { downstream.enqueueConnectionFailure() }

    val responses =
      (1..CIRCUIT_BREAKER_ATTEMPTS).map {
        restApi.get(
          "/_test/proxy?downstreamBaseUrl={base}",
          downstream.baseUrl(),
        ).asUser("dave").execute()
      }

    assertThat(responses).allMatch { it.status.is5xxServerError }
    assertThat(
      downstream.requestCount(),
    ).isLessThan(CIRCUIT_BREAKER_ATTEMPTS * RETRY_MAX_ATTEMPTS)
  }

  @Test
  fun `forwards the inbound bearer token to a trusted downstream host`() {
    downstream.enqueueSuccess(mapOf("ok" to true))

    restApi.get(
      "/_test/proxy?downstreamBaseUrl={base}",
      downstream.baseUrl(),
    ).asUser("dave").execute()

    assertThat(downstream.takenRequestAuthorizationHeader()).isNotNull().startsWith("Bearer ")
  }

  @Test
  fun `translates a downstream ErrorResponse body into the matching local exception and status`() {
    downstream.enqueueError(
      HttpStatus.NOT_FOUND.value(),
      ErrorResponse(
        errorCode = 0,
        errorCodeHex = "0x0",
        message = "widget not found upstream",
        path = "/upstream/widgets/1",
      ),
    )

    val response =
      restApi.get("/_test/proxy?downstreamBaseUrl={base}", downstream.baseUrl())
        .asUser("dave")
        .execute()

    assertThat(response.status).isEqualTo(HttpStatus.NOT_FOUND)
    assertThat(response.errorResponse().message).isEqualTo("widget not found upstream")
  }
}
