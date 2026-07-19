package io.github.ankushtripathi.commontest.contract

import org.assertj.core.api.Assertions.assertThat
import org.springframework.http.HttpStatusCode

import io.github.ankushtripathi.common.contract.BaseResponse
import io.github.ankushtripathi.commontest.rest.ApiResponse
import io.github.ankushtripathi.commontest.rest.RestApiTestDsl

@PublishedApi
internal const val PAGE_INDEX_OFFSET = 1

/**
 * Contract-testing helpers - not a new assertion framework, just extension functions asserting
 * that a live response conforms to common-library's own contract shapes
 * ([io.github.ankushtripathi.common.exception.model.ErrorResponse],
 * [io.github.ankushtripathi.common.contract.PagedResponse], and the OpenAPI schema
 * `CommonOpenApiCustomizer` contributes).
 */
fun ApiResponse.assertErrorResponseShape(
  expectedStatus: HttpStatusCode,
  expectedErrorCodeHex: String? = null,
) {
  assertThat(status).isEqualTo(expectedStatus)
  val error = errorResponse()
  assertThat(error.message).isNotBlank()
  assertThat(error.path).isNotBlank()
  assertThat(error.errorCodeHex).isNotBlank()
  expectedErrorCodeHex?.let { assertThat(error.errorCodeHex).isEqualTo(it) }
}

inline fun <reified T : BaseResponse> ApiResponse.assertPagedResponseShape(
  expectedPage: Int? = null,
  expectedSize: Int? = null,
) {
  val paged = pagedResponse<T>()
  assertThat(paged.content.size.toLong()).isLessThanOrEqualTo(paged.totalElements)
  assertThat(paged.totalPages).isGreaterThanOrEqualTo(0)
  assertThat(paged.hasNext).isEqualTo(paged.page < paged.totalPages - PAGE_INDEX_OFFSET)
  expectedPage?.let { assertThat(paged.page).isEqualTo(it) }
  expectedSize?.let { assertThat(paged.size).isEqualTo(it) }
}

fun assertOpenApiContract(restApi: RestApiTestDsl) {
  val response = restApi.get("/v3/api-docs").execute()
  assertThat(response.status.is2xxSuccessful).isTrue()

  val schema = response.body<Map<String, Any?>>()
  val components = schema.componentsOrFail()
  val bearerAuth = components.sectionOrFail("securitySchemes").sectionOrFail("bearerAuth")
  assertThat(bearerAuth["type"]).isEqualTo("http")
  assertThat(bearerAuth["scheme"]).isEqualTo("bearer")
  assertThat(bearerAuth["bearerFormat"]).isEqualTo("JWT")

  val schemas = components.sectionOrFail("schemas")
  assertThat(schemas).containsKey("ErrorResponse")
}

private fun Map<String, Any?>.componentsOrFail(): Map<String, Any?> = sectionOrFail("components")

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.sectionOrFail(key: String): Map<String, Any?> =
  this[key] as? Map<String, Any?> ?: error("OpenAPI schema missing '$key'")
