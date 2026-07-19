package io.github.ankushtripathi.common.client.interceptor

import java.io.IOException
import java.net.URI
import java.time.Duration

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpResponse

import io.github.resilience4j.bulkhead.BulkheadRegistry
import io.github.resilience4j.circuitbreaker.CallNotPermittedException
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import io.github.resilience4j.retry.RetryConfig
import io.github.resilience4j.retry.RetryRegistry
import io.mockk.every
import io.mockk.mockk

private const val CIRCUIT_BREAKER_SLIDING_WINDOW_SIZE = 2
private const val RETRY_MAX_ATTEMPTS = 3
private const val LENIENT_MINIMUM_NUMBER_OF_CALLS = 100

class ResilienceClientHttpRequestInterceptorTest {
  // Lenient enough that RETRY_MAX_ATTEMPTS failures against one host never trip it - the retry
  // tests below are only about retry behavior, not circuit-breaker behavior.
  private val lenientCircuitBreakerRegistry =
    CircuitBreakerRegistry.of(
      CircuitBreakerConfig.custom().minimumNumberOfCalls(LENIENT_MINIMUM_NUMBER_OF_CALLS).build(),
    )
  private val bulkheadRegistry = BulkheadRegistry.ofDefaults()
  private val retryRegistry =
    RetryRegistry.of(
      RetryConfig.custom<Any>().maxAttempts(
        RETRY_MAX_ATTEMPTS,
      ).waitDuration(Duration.ofMillis(1)).build(),
    )

  private fun interceptor(
    retryableMethods: Set<HttpMethod>,
    circuitBreakerRegistry: CircuitBreakerRegistry = lenientCircuitBreakerRegistry,
  ) = ResilienceClientHttpRequestInterceptor(
    circuitBreakerRegistry,
    bulkheadRegistry,
    retryRegistry,
    retryableMethods,
  )

  private fun requestTo(
    uri: String,
    method: HttpMethod,
  ): HttpRequest {
    val request = mockk<HttpRequest>()
    every { request.uri } returns URI.create(uri)
    every { request.method } returns method
    return request
  }

  @Test
  fun `retries a retryable method on failure up to max attempts`() {
    val request = requestTo("http://host-a:80/x", HttpMethod.GET)
    var callCount = 0
    val execution =
      ClientHttpRequestExecution { _, _ ->
        callCount++
        throw IOException("boom")
      }

    assertThrows(IOException::class.java) {
      interceptor(setOf(HttpMethod.GET)).intercept(request, ByteArray(0), execution)
    }

    assertEquals(RETRY_MAX_ATTEMPTS, callCount)
  }

  @Test
  fun `does not retry a non-retryable method on failure`() {
    val request = requestTo("http://host-b:80/x", HttpMethod.POST)
    var callCount = 0
    val execution =
      ClientHttpRequestExecution { _, _ ->
        callCount++
        throw IOException("boom")
      }

    assertThrows(IOException::class.java) {
      interceptor(setOf(HttpMethod.GET)).intercept(request, ByteArray(0), execution)
    }

    assertEquals(1, callCount)
  }

  @Test
  fun `circuit breaker state is isolated per host`() {
    val tightCircuitBreakerRegistry =
      CircuitBreakerRegistry.of(
        CircuitBreakerConfig.custom()
          .slidingWindowSize(CIRCUIT_BREAKER_SLIDING_WINDOW_SIZE)
          .minimumNumberOfCalls(CIRCUIT_BREAKER_SLIDING_WINDOW_SIZE)
          .failureRateThreshold(50f)
          .waitDurationInOpenState(Duration.ofMinutes(1))
          .build(),
      )
    val failingExecution = ClientHttpRequestExecution { _, _ -> throw IOException("boom") }
    val succeedingResponse = mockk<ClientHttpResponse>()
    val succeedingExecution = ClientHttpRequestExecution { _, _ -> succeedingResponse }
    val i = interceptor(emptySet(), tightCircuitBreakerRegistry)

    repeat(CIRCUIT_BREAKER_SLIDING_WINDOW_SIZE) {
      assertThrows(IOException::class.java) {
        i.intercept(
          requestTo("http://host-a:80/x", HttpMethod.POST),
          ByteArray(0),
          failingExecution,
        )
      }
    }

    assertThrows(CallNotPermittedException::class.java) {
      i.intercept(
        requestTo("http://host-a:80/x", HttpMethod.POST),
        ByteArray(0),
        failingExecution,
      )
    }

    val result =
      i.intercept(
        requestTo("http://host-b:80/x", HttpMethod.POST),
        ByteArray(0),
        succeedingExecution,
      )
    assertSame(succeedingResponse, result)
  }
}
