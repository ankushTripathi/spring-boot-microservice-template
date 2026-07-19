package io.github.ankushtripathi.commontest.rest

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import com.fasterxml.jackson.databind.ObjectMapper

import io.github.ankushtripathi.common.contract.BaseResponse
import io.github.ankushtripathi.common.contract.PagedResponse
import io.github.ankushtripathi.common.exception.model.ErrorResponse

/**
 * The outcome of a [RestApiTestDsl] call. 4xx/5xx responses land here just like 2xx ones - the
 * DSL never throws on an error status - so assertions can inspect an error body directly instead
 * of first catching an exception.
 */
class ApiResponse(
  val status: HttpStatusCode,
  val rawBody: String,
  val headers: HttpHeaders,
  @PublishedApi internal val objectMapper: ObjectMapper,
) {
  inline fun <reified T> body(): T = objectMapper.readValue(rawBody, T::class.java)

  fun errorResponse(): ErrorResponse = objectMapper.readValue(rawBody, ErrorResponse::class.java)

  @Suppress("UNCHECKED_CAST")
  inline fun <reified T : BaseResponse> pagedResponse(): PagedResponse<T> {
    val type =
      objectMapper.typeFactory.constructParametricType(
        PagedResponse::class.java,
        T::class.java,
      )
    return objectMapper.readValue<Any>(rawBody, type) as PagedResponse<T>
  }
}
