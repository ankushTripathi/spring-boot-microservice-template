package io.github.ankushtripathi.common.client.interceptor

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpRequest
import org.springframework.http.client.ClientHttpRequestExecution
import org.springframework.http.client.ClientHttpRequestInterceptor
import org.springframework.http.client.ClientHttpResponse

import io.github.ankushtripathi.common.security.CurrentPrincipalAccessor

/**
 * Forwards the current request's raw, unverified bearer token ([CurrentPrincipalAccessor.current]'s
 * `rawToken`) to trusted internal hosts only - never blanket-forwarded, and never sent to a host
 * outside [trustedHosts]. The raw token is relayed untouched (not re-derived or re-signed); this
 * doesn't trust anything new, it just relays what already arrived on the inbound request. A
 * caller-set `Authorization` header on the outbound request is never overwritten.
 */
class AuthPropagationClientHttpRequestInterceptor(
  private val currentPrincipalAccessor: CurrentPrincipalAccessor,
  private val trustedHosts: Set<String>,
) : ClientHttpRequestInterceptor {
  override fun intercept(
    request: HttpRequest,
    body: ByteArray,
    execution: ClientHttpRequestExecution,
  ): ClientHttpResponse {
    val rawToken = currentPrincipalAccessor.current()?.rawToken
    val hasAuthorizationHeader = request.headers.containsKey(HttpHeaders.AUTHORIZATION)
    if (rawToken != null && !hasAuthorizationHeader && request.uri.host in trustedHosts) {
      request.headers.set(HttpHeaders.AUTHORIZATION, "Bearer $rawToken")
    }
    return execution.execute(request, body)
  }
}
