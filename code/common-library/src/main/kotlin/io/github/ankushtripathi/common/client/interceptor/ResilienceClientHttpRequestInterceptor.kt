package io.github.ankushtripathi.common.client.interceptor

import java.util.concurrent.Callable

import org.springframework.http.HttpMethod
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse

import io.github.resilience4j.bulkhead.Bulkhead
import io.github.resilience4j.bulkhead.BulkheadRegistry
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import io.github.resilience4j.retry.Retry
import io.github.resilience4j.retry.RetryRegistry

/**
 * Wraps every outbound call with a circuit breaker and a bulkhead, both looked up per downstream
 * host (`"<host>:<port>"`) so one slow or failing downstream can't exhaust the shared connection
 * pool or open the breaker for calls to other, healthy downstreams. Retry is added on top only
 * for [retryableMethods] (safe methods by default) - retrying a non-idempotent call risks
 * duplicate side effects if the server processed the request but the response was lost.
 *
 * This must be the outermost interceptor on the `RestClient.Builder` so a retry re-runs every
 * inner interceptor (auth-propagation, logging) on each attempt.
 */
class ResilienceClientHttpRequestInterceptor(
  private val circuitBreakerRegistry: CircuitBreakerRegistry,
  private val bulkheadRegistry: BulkheadRegistry,
  private val retryRegistry: RetryRegistry,
  private val retryableMethods: Set<HttpMethod>,
) : ClientHttpRequestInterceptor {
  override fun intercept(
    request: HttpRequest,
    body: ByteArray,
    execution: ClientHttpRequestExecution,
  ): ClientHttpResponse {
    val instanceName = "${request.uri.host}:${request.uri.port}"
    val call = Callable { execution.execute(request, body) }

    val withBulkhead = Bulkhead.decorateCallable(bulkheadRegistry.bulkhead(instanceName), call)
    val withCircuitBreaker =
      CircuitBreaker.decorateCallable(
        circuitBreakerRegistry.circuitBreaker(instanceName),
        withBulkhead,
      )
    val decorated =
      if (request.method in retryableMethods) {
        Retry.decorateCallable(retryRegistry.retry(instanceName), withCircuitBreaker)
      } else {
        withCircuitBreaker
      }

    return decorated.call()
  }
}
