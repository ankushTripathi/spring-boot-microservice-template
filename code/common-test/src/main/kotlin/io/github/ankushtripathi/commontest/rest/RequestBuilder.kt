package io.github.ankushtripathi.commontest.rest

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.web.client.RestClient
import com.fasterxml.jackson.databind.ObjectMapper

import io.github.ankushtripathi.commontest.jwt.JwtTestTokenFactory

/**
 * Fluent builder for a single [RestApiTestDsl] call - set headers/auth, then [execute] to get an
 * [ApiResponse] regardless of the returned HTTP status.
 */
class RequestBuilder internal constructor(
  private val restClient: RestClient,
  private val method: HttpMethod,
  private val path: String,
  private val uriVariables: List<Any?>,
  private val body: Any?,
  private val objectMapper: ObjectMapper,
) {
  private val headers = mutableMapOf<String, String>()

  fun header(
    name: String,
    value: String,
  ): RequestBuilder = apply { headers[name] = value }

  /**
   * Sets an `Authorization: Bearer <jwt>` header for [subject]. [signed] defaults to `true` - the
   * default `common.security.verification-mode: jwks` only resolves a principal for a token it can
   * actually verify (see `BaseIntegrationTest`'s JWKS stub), so that's what most tests want. Pass
   * `signed = false` to exercise a token that isn't attributed to any principal at all (still not
   * blocked - `SecurityContextFilter` fails open either way).
   */
  fun asUser(
    subject: String,
    roles: Set<String> = emptySet(),
    signed: Boolean = true,
  ): RequestBuilder {
    val token =
      if (signed) {
        JwtTestTokenFactory.signed(subject, roles)
      } else {
        JwtTestTokenFactory.unverified(subject, roles)
      }
    return header(HttpHeaders.AUTHORIZATION, "Bearer $token")
  }

  // RestClient's uri(String, Object...) has no List-accepting overload, so the spread is required.
  @Suppress("SpreadOperator")
  fun execute(): ApiResponse {
    val requestSpec = restClient.method(method).uri(path, *uriVariables.toTypedArray())
    headers.forEach { (name, value) -> requestSpec.header(name, value) }
    body?.let { requestSpec.body(it) }
    return requestSpec.exchangeForRequiredValue { _, response ->
      ApiResponse(
        response.statusCode,
        response.bodyTo(String::class.java).orEmpty(),
        response.headers,
        objectMapper,
      )
    }
  }
}
