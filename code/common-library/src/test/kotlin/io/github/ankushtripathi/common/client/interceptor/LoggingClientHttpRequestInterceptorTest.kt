package io.github.ankushtripathi.common.client.interceptor

import java.io.IOException
import java.net.URI

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpRequest
import org.springframework.http.HttpStatus
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpResponse

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import io.mockk.every
import io.mockk.mockk

class LoggingClientHttpRequestInterceptorTest {
  private lateinit var logger: Logger
  private lateinit var appender: ListAppender<ILoggingEvent>

  @BeforeEach
  fun setUp() {
    logger = LoggerFactory.getLogger(LoggingClientHttpRequestInterceptor::class.java) as Logger
    appender = ListAppender()
    appender.start()
    logger.addAppender(appender)
  }

  @AfterEach
  fun tearDown() {
    logger.detachAppender(appender)
  }

  private fun requestTo(uri: String): HttpRequest {
    val request = mockk<HttpRequest>()
    every { request.uri } returns URI.create(uri)
    every { request.method } returns HttpMethod.GET
    every { request.headers } returns HttpHeaders()
    return request
  }

  private fun responseWithHeaders(headers: HttpHeaders): ClientHttpResponse {
    val response = mockk<ClientHttpResponse>()
    every { response.statusCode } returns HttpStatus.OK
    every { response.headers } returns headers
    return response
  }

  private fun loggedArguments(): String =
    appender.list.single().argumentArray?.joinToString { it.toString() }.orEmpty()

  @Test
  fun `never logs the Authorization header even when it is in the allowlist`() {
    val responseHeaders = HttpHeaders()
    responseHeaders.set(HttpHeaders.AUTHORIZATION, "Bearer secret-token")
    val execution = ClientHttpRequestExecution { _, _ -> responseWithHeaders(responseHeaders) }
    val interceptor = LoggingClientHttpRequestInterceptor(setOf(HttpHeaders.AUTHORIZATION))

    interceptor.intercept(requestTo("http://host:80/x"), ByteArray(0), execution)

    assertFalse(loggedArguments().contains("secret-token"))
  }

  @Test
  fun `logs an allowlisted header`() {
    val responseHeaders = HttpHeaders()
    responseHeaders.set("X-Trace-Id", "trace-123")
    val execution = ClientHttpRequestExecution { _, _ -> responseWithHeaders(responseHeaders) }
    val interceptor = LoggingClientHttpRequestInterceptor(setOf("X-Trace-Id"))

    interceptor.intercept(requestTo("http://host:80/x"), ByteArray(0), execution)

    assertTrue(loggedArguments().contains("trace-123"))
  }

  @Test
  fun `logs and rethrows when the call fails`() {
    val execution = ClientHttpRequestExecution { _, _ -> throw IOException("boom") }
    val interceptor = LoggingClientHttpRequestInterceptor(emptySet())

    assertThrows(IOException::class.java) {
      interceptor.intercept(requestTo("http://host:80/x"), ByteArray(0), execution)
    }

    assertEquals(1, appender.list.size)
  }
}
