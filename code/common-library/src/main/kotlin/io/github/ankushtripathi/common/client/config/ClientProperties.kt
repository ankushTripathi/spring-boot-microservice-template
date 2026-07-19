package io.github.ankushtripathi.common.client.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.http.HttpMethod

private const val DEFAULT_CONNECT_TIMEOUT_MILLIS = 3000L
private const val DEFAULT_READ_TIMEOUT_MILLIS = 5000L
private const val DEFAULT_RETRY_MAX_ATTEMPTS = 3
private const val DEFAULT_RETRY_WAIT_DURATION_MILLIS = 200L
private const val DEFAULT_CIRCUIT_BREAKER_FAILURE_RATE_THRESHOLD = 50f
private const val DEFAULT_CIRCUIT_BREAKER_SLIDING_WINDOW_SIZE = 20
private const val DEFAULT_CIRCUIT_BREAKER_WAIT_DURATION_IN_OPEN_STATE_SECONDS = 30L
private const val DEFAULT_BULKHEAD_MAX_CONCURRENT_CALLS = 25

/**
 * Toggles for the outbound HTTP client auto-configuration shipped by common-library.
 */
@ConfigurationProperties(prefix = "common.client")
data class ClientProperties(
  val connectTimeoutMillis: Long = DEFAULT_CONNECT_TIMEOUT_MILLIS,
  val readTimeoutMillis: Long = DEFAULT_READ_TIMEOUT_MILLIS,
  val resilience: Resilience = Resilience(),
  val logging: Logging = Logging(),
  val authPropagation: AuthPropagation = AuthPropagation(),
) {
  /**
   * Circuit-breaker/bulkhead/retry defaults, applied per downstream host.
   */
  data class Resilience(
    val retryableMethods: Set<HttpMethod> =
      setOf(HttpMethod.GET, HttpMethod.PUT, HttpMethod.DELETE),
    val retryMaxAttempts: Int = DEFAULT_RETRY_MAX_ATTEMPTS,
    val retryWaitDurationMillis: Long = DEFAULT_RETRY_WAIT_DURATION_MILLIS,
    val circuitBreakerFailureRateThreshold: Float = DEFAULT_CIRCUIT_BREAKER_FAILURE_RATE_THRESHOLD,
    val circuitBreakerSlidingWindowSize: Int = DEFAULT_CIRCUIT_BREAKER_SLIDING_WINDOW_SIZE,
    val circuitBreakerWaitDurationInOpenStateSeconds: Long =
      DEFAULT_CIRCUIT_BREAKER_WAIT_DURATION_IN_OPEN_STATE_SECONDS,
    val bulkheadMaxConcurrentCalls: Int = DEFAULT_BULKHEAD_MAX_CONCURRENT_CALLS,
  )

  /**
   * Only header names in [headerAllowlist] are logged - `Authorization`/`Proxy-Authorization`/
   * `Cookie`/`Set-Cookie` are never logged regardless of this configuration.
   */
  data class Logging(val headerAllowlist: Set<String> = emptySet())

  /**
   * `trustedHosts` is empty by default - auth propagation is opt-in, never blanket-forwarded.
   */
  data class AuthPropagation(val trustedHosts: Set<String> = emptySet())
}
