package io.github.ankushtripathi.commontest.stub

import org.junit.jupiter.api.extension.AfterEachCallback
import org.junit.jupiter.api.extension.BeforeEachCallback
import org.junit.jupiter.api.extension.ExtensionContext

import io.github.ankushtripathi.common.exception.model.ErrorResponse
import okhttp3.mockwebserver.MockWebServer

private const val DEFAULT_SUCCESS_STATUS = 200

/**
 * JUnit5 extension starting/stopping a fresh [DownstreamStub] per test method - register with
 * `@RegisterExtension val downstream = DownstreamStubExtension()` and call its methods directly.
 */
class DownstreamStubExtension : BeforeEachCallback, AfterEachCallback {
  private lateinit var server: MockWebServer
  private lateinit var delegate: DownstreamStub

  fun baseUrl(): String = delegate.baseUrl()

  fun enqueueSuccess(
    body: Any,
    status: Int = DEFAULT_SUCCESS_STATUS,
  ) = delegate.enqueueSuccess(
    body,
    status,
  )

  fun enqueueError(
    status: Int,
    errorResponse: ErrorResponse,
  ) = delegate.enqueueError(
    status,
    errorResponse,
  )

  fun enqueueConnectionFailure() = delegate.enqueueConnectionFailure()

  fun enqueueFailuresThenSuccess(
    failureCount: Int,
    successBody: Any,
  ) = delegate.enqueueFailuresThenSuccess(failureCount, successBody)

  fun takenRequestAuthorizationHeader(): String? = delegate.takenRequestAuthorizationHeader()

  fun requestCount(): Int = delegate.requestCount()

  override fun beforeEach(context: ExtensionContext) {
    server = MockWebServer().apply { start() }
    delegate = DownstreamStub(server)
  }

  override fun afterEach(context: ExtensionContext) {
    server.shutdown()
  }
}
