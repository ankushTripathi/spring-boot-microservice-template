package io.github.ankushtripathi.common.openapi.config

import org.springdoc.core.customizers.GlobalOpenApiCustomizer
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.context.annotation.Bean

import io.github.ankushtripathi.common.openapi.CommonOpenApiCustomizer
import io.swagger.v3.oas.models.OpenAPI

/**
 * Auto-configures the shared OpenAPI customization (Bearer security scheme + reusable
 * `ErrorResponse` schema) whenever springdoc-openapi is on the classpath - opt-in per
 * microservice via its own `springdoc-openapi-starter-webmvc-ui` dependency.
 */
@AutoConfiguration
@ConditionalOnClass(OpenAPI::class)
class OpenApiAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  fun commonOpenApiCustomizer(): GlobalOpenApiCustomizer = CommonOpenApiCustomizer()
}
