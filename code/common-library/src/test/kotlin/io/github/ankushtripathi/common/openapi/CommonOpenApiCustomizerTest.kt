package io.github.ankushtripathi.common.openapi

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.media.Schema
import io.swagger.v3.oas.models.security.SecurityScheme

class CommonOpenApiCustomizerTest {
  private val customizer = CommonOpenApiCustomizer()

  @Test
  fun `registers the bearer security scheme when none exists`() {
    val openApi = OpenAPI()

    customizer.customise(openApi)

    val scheme = openApi.components.securitySchemes["bearerAuth"]
    assertEquals(SecurityScheme.Type.HTTP, scheme?.type)
    assertEquals("bearer", scheme?.scheme)
    assertEquals("JWT", scheme?.bearerFormat)
  }

  @Test
  fun `registers the ErrorResponse schema with its real properties`() {
    val openApi = OpenAPI()

    customizer.customise(openApi)

    val schema = openApi.components.schemas["ErrorResponse"]
    assertNotNull(schema)
    val propertyNames = schema?.properties?.keys.orEmpty()
    assertTrue(
      propertyNames.containsAll(
        listOf("errorCode", "errorCodeHex", "message", "path", "timestamp"),
      ),
    )
  }

  @Test
  fun `does not overwrite an existing bearer security scheme`() {
    val existing = SecurityScheme().type(SecurityScheme.Type.APIKEY)
    val components = Components().addSecuritySchemes("bearerAuth", existing)
    val openApi = OpenAPI().components(components)

    customizer.customise(openApi)

    assertSame(existing, openApi.components.securitySchemes["bearerAuth"])
  }

  @Test
  fun `does not overwrite an existing ErrorResponse schema`() {
    val existing = Schema<Any>()
    val components = Components().addSchemas("ErrorResponse", existing)
    val openApi = OpenAPI().components(components)

    customizer.customise(openApi)

    assertSame(existing, openApi.components.schemas["ErrorResponse"])
  }
}
