package io.github.ankushtripathi.common.security.authorization.config

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.web.servlet.config.annotation.InterceptorRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

import io.github.ankushtripathi.common.security.CurrentPrincipalAccessor
import io.github.ankushtripathi.common.security.authorization.AuthorizationInterceptor
import io.github.ankushtripathi.common.security.config.SecurityContextAutoConfiguration
import jakarta.servlet.Servlet

/**
 * Auto-configures [AuthorizationInterceptor] - the real authorization gate - on top of whatever
 * [io.github.ankushtripathi.common.security.CurrentPrincipal] [SecurityContextAutoConfiguration]
 * resolved. Independently toggleable from `common.security.enabled`: if security-context
 * resolution is disabled, [CurrentPrincipalAccessor.current] always returns `null`, so anything
 * requiring authentication here (via [io.github.ankushtripathi.common.security.authorization.RequireRoles],
 * [io.github.ankushtripathi.common.security.authorization.Authenticated], `authenticated-paths`,
 * or a `default-policy` other than `permit_all`) will always reject - set
 * `common.security.authorization.enabled: false` too (or keep `default-policy: permit_all` with
 * no annotated endpoints) for services that intentionally skip both, e.g. fully internal,
 * mesh-authenticated services.
 */
@AutoConfiguration(after = [SecurityContextAutoConfiguration::class])
@ConditionalOnClass(Servlet::class)
@EnableConfigurationProperties(AuthorizationProperties::class)
class AuthorizationAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
    prefix = "common.security.authorization",
    name = ["enabled"],
    matchIfMissing = true,
  )
  fun authorizationInterceptor(
    accessor: CurrentPrincipalAccessor,
    properties: AuthorizationProperties,
  ): AuthorizationInterceptor = AuthorizationInterceptor(accessor, properties)

  @Bean
  @ConditionalOnProperty(
    prefix = "common.security.authorization",
    name = ["enabled"],
    matchIfMissing = true,
  )
  fun authorizationWebMvcConfigurer(interceptor: AuthorizationInterceptor): WebMvcConfigurer =
    object : WebMvcConfigurer {
      override fun addInterceptors(registry: InterceptorRegistry) {
        registry.addInterceptor(interceptor)
      }
    }
}
