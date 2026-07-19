package io.github.ankushtripathi.common.security.config

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.core.Ordered

import io.github.ankushtripathi.common.security.context.ThreadLocalCurrentPrincipalAccessor
import io.github.ankushtripathi.common.security.filter.SecurityContextFilter
import io.github.ankushtripathi.common.security.jwt.GatewayTrustedJwtVerifier
import io.github.ankushtripathi.common.security.jwt.JwksJwtVerifier
import io.github.ankushtripathi.common.security.jwt.JwtVerifier
import jakarta.servlet.Servlet

private const val FILTER_ORDER_OFFSET = 5

/**
 * Auto-configures the security-context filter: resolves the request's principal via a
 * [JwtVerifier] (see [SecurityContextProperties.verificationMode] for the `jwks`-vs-`gateway`
 * choice) and makes it available via [ThreadLocalCurrentPrincipalAccessor]. Ordered ahead of
 * [io.github.ankushtripathi.common.observability.config.ObservabilityWebAutoConfiguration]'s
 * request filter (`HIGHEST_PRECEDENCE + 10`) so the principal's MDC key is already present when
 * that filter logs its "request completed" line.
 */
@AutoConfiguration
@ConditionalOnClass(Servlet::class)
@EnableConfigurationProperties(SecurityContextProperties::class)
class SecurityContextAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  fun currentPrincipalAccessor(): ThreadLocalCurrentPrincipalAccessor =
    ThreadLocalCurrentPrincipalAccessor()

  @Bean
  @ConditionalOnMissingBean(JwtVerifier::class)
  @ConditionalOnProperty(
    prefix = "common.security",
    name = ["verification-mode"],
    havingValue = "gateway",
  )
  fun gatewayJwtVerifier(properties: SecurityContextProperties): JwtVerifier =
    GatewayTrustedJwtVerifier(properties.rolesClaim)

  @Bean
  @ConditionalOnMissingBean(JwtVerifier::class)
  @ConditionalOnProperty(
    prefix = "common.security",
    name = ["verification-mode"],
    havingValue = "jwks",
    matchIfMissing = true,
  )
  fun jwksJwtVerifier(properties: SecurityContextProperties): JwtVerifier {
    val jwkSetUri =
      requireNotNull(properties.jwkSetUri) {
        "common.security.jwk-set-uri must be set when common.security.verification-mode is " +
          "'jwks' (the default) - either set it to your IdP's JWKS endpoint, or switch to " +
          "common.security.verification-mode=gateway to trust an upstream gateway/IdP instead."
      }
    return JwksJwtVerifier(jwkSetUri, properties.rolesClaim)
  }

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
    prefix = "common.security",
    name = ["enabled"],
    matchIfMissing = true,
  )
  fun securityContextFilter(
    accessor: ThreadLocalCurrentPrincipalAccessor,
    verifier: JwtVerifier,
  ): SecurityContextFilter = SecurityContextFilter(accessor, verifier)

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
    prefix = "common.security",
    name = ["enabled"],
    matchIfMissing = true,
  )
  fun securityContextFilterRegistration(
    filter: SecurityContextFilter,
  ): FilterRegistrationBean<SecurityContextFilter> {
    val registration = FilterRegistrationBean(filter)
    registration.order = Ordered.HIGHEST_PRECEDENCE + FILTER_ORDER_OFFSET
    return registration
  }
}
