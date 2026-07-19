package io.github.ankushtripathi.commontest.stub

import java.util.concurrent.TimeUnit

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule

import io.github.ankushtripathi.common.exception.model.ErrorResponse
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy

private const val DEFAULT_SUCCESS_STATUS = 200
private const val CONTENT_TYPE_HEADER = "Content-Type"
private const val JSON_CONTENT_TYPE = "application/json"
private const val TAKE_REQUEST_TIMEOUT_SECONDS = 5L

/**
 * Wraps a single OkHttp [MockWebServer] as a stand-in downstream host for exercising
 * `common.client`'s resilience/auth-propagation/downstream-error-translation behavior end to end.
 * Chosen over WireMock: every scenario here is "one host, canned responses in order" - exactly
 * MockWebServer's [MockWebServer.enqueue] model - without a second embedded-servlet dependency.
 *
 * [ResilienceClientHttpRequestInterceptor][io.github.ankushtripathi.common.client.interceptor.ResilienceClientHttpRequestInterceptor]
 * only feeds resilience4j a failure when `execution.execute(...)` itself throws - an HTTP error
 * *status* (4xx/5xx) is a normal, non-throwing [okhttp3.mockwebserver.MockResponse] as far as that
 * interceptor is concerned, since status-code translation happens later, in `RestClient`'s own
 * status handling. So retry/circuit-breaker scenarios need [enqueueConnectionFailure] (a real
 * connection-level I/O failure), not [enqueueError].
 */
class DownstreamStub internal constructor(private val server: MockWebServer) {
  private val objectMapper: ObjectMapper =
    ObjectMapper().registerKotlinModule().registerModule(
      JavaTimeModule(),
    )

  fun baseUrl(): String = server.url("/").toString().removeSuffix("/")

  fun enqueueSuccess(
    body: Any,
    status: Int = DEFAULT_SUCCESS_STATUS,
  ) {
    server.enqueue(
      MockResponse()
        .setResponseCode(status)
        .addHeader(CONTENT_TYPE_HEADER, JSON_CONTENT_TYPE)
        .setBody(objectMapper.writeValueAsString(body)),
    )
  }

  fun enqueueError(
    status: Int,
    errorResponse: ErrorResponse,
  ) = enqueueSuccess(
    errorResponse,
    status,
  )

  fun enqueueConnectionFailure() {
    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
  }

  fun enqueueFailuresThenSuccess(
    failureCount: Int,
    successBody: Any,
  ) {
    repeat(failureCount) { enqueueConnectionFailure() }
    enqueueSuccess(successBody)
  }

  fun takenRequestAuthorizationHeader(): String? =
    server.takeRequest(
      TAKE_REQUEST_TIMEOUT_SECONDS,
      TimeUnit.SECONDS,
    )?.getHeader("Authorization")

  fun requestCount(): Int = server.requestCount
}
