package io.github.ankushtripathi.setup.microservice.widget

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.commontest.contract.assertOpenApiContract
import io.github.ankushtripathi.commontest.integration.BaseIntegrationTest

class WidgetOpenApiContractE2ETest : BaseIntegrationTest() {
  @Test
  fun `publishes the bearerAuth scheme, ErrorResponse schema, and widget paths`() {
    assertOpenApiContract(restApi)

    val schema = restApi.get("/v3/api-docs").execute().body<Map<String, Any?>>()

    @Suppress("UNCHECKED_CAST")
    val paths = schema["paths"] as? Map<String, Any?> ?: error("OpenAPI schema missing 'paths'")
    assertThat(paths).containsKey("/api/widgets")
    assertThat(paths).containsKey("/api/widgets/{id}")
  }
}
