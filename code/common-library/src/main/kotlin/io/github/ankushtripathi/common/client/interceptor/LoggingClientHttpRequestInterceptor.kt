package io.github.ankushtripathi.common.client.interceptor

import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse

import net.logstash.logback.argument.StructuredArguments.kv

private const val UNKNOWN_STATUS = -1
private const val NANOS_PER_MILLI = 1_000_000L

private val ALWAYS_EXCLUDED_HEADERS =
  setOf(
    HttpHeaders.AUTHORIZATION,
    HttpHeaders.PROXY_AUTHORIZATION,
    HttpHeaders.COOKIE,
    HttpHeaders.SET_COOKIE,
  )

/**
 * Logs one structured line per outbound call (method, path, status, duration). Only header names
 * present in [headerAllowlist] are included, and `Authorization`/`Proxy-Authorization`/`Cookie`/
 * `Set-Cookie` are always excluded regardless of what [headerAllowlist] contains - a safety net,
 * not solely reliant on correct configuration. Logs even when the call throws, so a downstream
 * failure is still visible.
 */
class LoggingClientHttpRequestInterceptor(
  private val headerAllowlist: Set<String>,
) : ClientHttpRequestInterceptor {
  private val log = LoggerFactory.getLogger(LoggingClientHttpRequestInterceptor::class.java)

  override fun intercept(
    request: HttpRequest,
    body: ByteArray,
    execution: ClientHttpRequestExecution,
  ): ClientHttpResponse {
    val startNanos = System.nanoTime()
    var statusValue = UNKNOWN_STATUS
    var responseHeaders: HttpHeaders = HttpHeaders.EMPTY
    try {
      val response = execution.execute(request, body)
      statusValue = response.statusCode.value()
      responseHeaders = response.headers
      return response
    } finally {
      logCallCompleted(
        request,
        statusValue,
        responseHeaders,
        (System.nanoTime() - startNanos) / NANOS_PER_MILLI,
      )
    }
  }

  private fun logCallCompleted(
    request: HttpRequest,
    status: Int,
    responseHeaders: HttpHeaders,
    durationMs: Long,
  ) {
    log.info(
      "http client call completed",
      kv("http.method", request.method),
      kv("http.path", request.uri.path),
      kv("http.status", status),
      kv("request.durationMs", durationMs),
      kv("request.headers", allowedHeaders(request.headers)),
      kv("response.headers", allowedHeaders(responseHeaders)),
    )
  }

  private fun allowedHeaders(headers: HttpHeaders): Map<String, List<String>> =
    headers.filterKeys { name ->
      headerAllowlist.any { it.equals(name, ignoreCase = true) } &&
        ALWAYS_EXCLUDED_HEADERS.none { it.equals(name, ignoreCase = true) }
    }
}
