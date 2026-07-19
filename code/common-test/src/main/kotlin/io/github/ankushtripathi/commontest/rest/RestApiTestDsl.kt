package io.github.ankushtripathi.commontest.rest

import org.springframework.http.HttpMethod
import org.springframework.web.client.RestClient
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.registerKotlinModule

/**
 * The common REST API testing DSL: a thin Kotlin wrapper around Spring's [RestClient] - the same
 * abstraction `common.client` standardizes on for outbound calls - for making requests against a
 * running [io.github.ankushtripathi.commontest.integration.BaseIntegrationTest] instance and
 * asserting on the result without ever having a 4xx/5xx short-circuit into an exception.
 */
class RestApiTestDsl(
  baseUrl: String,
  private val objectMapper: ObjectMapper = defaultObjectMapper(),
) {
  private val restClient: RestClient = RestClient.create(baseUrl)

  fun get(
    path: String,
    vararg uriVariables: Any?,
  ): RequestBuilder =
    request(
      HttpMethod.GET,
      path,
      null,
      *uriVariables,
    )

  fun post(
    path: String,
    body: Any? = null,
    vararg uriVariables: Any?,
  ): RequestBuilder = request(HttpMethod.POST, path, body, *uriVariables)

  fun put(
    path: String,
    body: Any? = null,
    vararg uriVariables: Any?,
  ): RequestBuilder = request(HttpMethod.PUT, path, body, *uriVariables)

  fun patch(
    path: String,
    body: Any? = null,
    vararg uriVariables: Any?,
  ): RequestBuilder = request(HttpMethod.PATCH, path, body, *uriVariables)

  fun delete(
    path: String,
    vararg uriVariables: Any?,
  ): RequestBuilder = request(HttpMethod.DELETE, path, null, *uriVariables)

  private fun request(
    method: HttpMethod,
    path: String,
    body: Any?,
    vararg uriVariables: Any?,
  ): RequestBuilder =
    RequestBuilder(restClient, method, path, uriVariables.toList(), body, objectMapper)

  /** Factory for this DSL's default [ObjectMapper] when the caller doesn't supply one. */
  companion object {
    private fun defaultObjectMapper(): ObjectMapper =
      ObjectMapper()
        .registerKotlinModule()
        .registerModule(JavaTimeModule())
        .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
  }
}
