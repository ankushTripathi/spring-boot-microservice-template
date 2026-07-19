package io.github.ankushtripathi.common.openapi

import org.springdoc.core.customizers.GlobalOpenApiCustomizer

import io.github.ankushtripathi.common.exception.model.ErrorResponse
import io.swagger.v3.core.converter.AnnotatedType
import io.swagger.v3.core.converter.ModelConverters
import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.security.SecurityScheme

private const val BEARER_SECURITY_SCHEME_NAME = "bearerAuth"
private const val ERROR_RESPONSE_SCHEMA_NAME = "ErrorResponse"

/**
 * Registers the shared Bearer security scheme and a reusable [ErrorResponse] schema once, so
 * every microservice's Swagger UI is consistent without per-service copy-paste. Never overwrites
 * either if a developer has already registered one under the same name. Deliberately does not
 * stamp default per-status responses onto every operation - common-library has no way to know
 * which status codes a given future endpoint can actually return.
 */
class CommonOpenApiCustomizer : GlobalOpenApiCustomizer {
  override fun customise(openApi: OpenAPI) {
    val components = openApi.components ?: Components().also { openApi.components = it }
    registerBearerSecurityScheme(components)
    registerErrorResponseSchema(components)
  }

  private fun registerBearerSecurityScheme(components: Components) {
    if (components.securitySchemes?.containsKey(BEARER_SECURITY_SCHEME_NAME) == true) return
    val scheme =
      SecurityScheme()
        .type(SecurityScheme.Type.HTTP)
        .scheme("bearer")
        .bearerFormat("JWT")
    components.addSecuritySchemes(BEARER_SECURITY_SCHEME_NAME, scheme)
  }

  private fun registerErrorResponseSchema(components: Components) {
    if (components.schemas?.containsKey(ERROR_RESPONSE_SCHEMA_NAME) == true) return
    val resolved =
      ModelConverters.getInstance().resolveAsResolvedSchema(
        AnnotatedType(ErrorResponse::class.java),
      )
    components.addSchemas(ERROR_RESPONSE_SCHEMA_NAME, resolved.schema)
    resolved.referencedSchemas?.forEach {
        (name, schema) ->
      components.addSchemas(name, schema)
    }
  }
}
