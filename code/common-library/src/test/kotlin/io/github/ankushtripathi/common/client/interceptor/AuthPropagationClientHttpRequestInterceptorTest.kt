package io.github.ankushtripathi.common.client.interceptor

import java.net.URI

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpResponse

import io.github.ankushtripathi.common.security.CurrentPrincipal
import io.github.ankushtripathi.common.security.CurrentPrincipalAccessor
import io.mockk.every
import io.mockk.mockk

private const val TRUSTED_HOST = "trusted-host"

class AuthPropagationClientHttpRequestInterceptorTest {
  private val accessor = mockk<CurrentPrincipalAccessor>()
  private val passThroughExecution =
    ClientHttpRequestExecution {
        _,
        _,
      ->
      mockk<ClientHttpResponse>()
    }

  private fun requestTo(
    uri: String,
    headers: HttpHeaders,
  ): HttpRequest {
    val request = mockk<HttpRequest>()
    every { request.uri } returns URI.create(uri)
    every { request.headers } returns headers
    return request
  }

  @Test
  fun `forwards the raw token to a trusted host`() {
    every { accessor.current() } returns CurrentPrincipal(subject = "alice", rawToken = "raw-token")
    val headers = HttpHeaders()
    val request = requestTo("http://$TRUSTED_HOST:80/x", headers)
    val interceptor = AuthPropagationClientHttpRequestInterceptor(accessor, setOf(TRUSTED_HOST))

    interceptor.intercept(request, ByteArray(0), passThroughExecution)

    assertEquals("Bearer raw-token", headers.getFirst(HttpHeaders.AUTHORIZATION))
  }

  @Test
  fun `does not forward to an untrusted host`() {
    every { accessor.current() } returns CurrentPrincipal(subject = "alice", rawToken = "raw-token")
    val headers = HttpHeaders()
    val request = requestTo("http://untrusted-host:80/x", headers)
    val interceptor = AuthPropagationClientHttpRequestInterceptor(accessor, setOf(TRUSTED_HOST))

    interceptor.intercept(request, ByteArray(0), passThroughExecution)

    assertNull(headers.getFirst(HttpHeaders.AUTHORIZATION))
  }

  @Test
  fun `does not overwrite an existing Authorization header`() {
    every { accessor.current() } returns CurrentPrincipal(subject = "alice", rawToken = "raw-token")
    val headers = HttpHeaders()
    headers.set(HttpHeaders.AUTHORIZATION, "Bearer caller-token")
    val request = requestTo("http://$TRUSTED_HOST:80/x", headers)
    val interceptor = AuthPropagationClientHttpRequestInterceptor(accessor, setOf(TRUSTED_HOST))

    interceptor.intercept(request, ByteArray(0), passThroughExecution)

    assertEquals("Bearer caller-token", headers.getFirst(HttpHeaders.AUTHORIZATION))
  }

  @Test
  fun `does nothing when there is no current principal`() {
    every { accessor.current() } returns null
    val headers = HttpHeaders()
    val request = requestTo("http://$TRUSTED_HOST:80/x", headers)
    val interceptor = AuthPropagationClientHttpRequestInterceptor(accessor, setOf(TRUSTED_HOST))

    interceptor.intercept(request, ByteArray(0), passThroughExecution)

    assertNull(headers.getFirst(HttpHeaders.AUTHORIZATION))
  }
}
