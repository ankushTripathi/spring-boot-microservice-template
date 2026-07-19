package io.github.ankushtripathi.common.security.config

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

import io.github.ankushtripathi.common.security.context.ThreadLocalCurrentPrincipalAccessor
import io.github.ankushtripathi.common.security.filter.SecurityContextFilter
import io.github.ankushtripathi.common.security.jwt.GatewayTrustedJwtVerifier
import io.github.ankushtripathi.common.security.jwt.JwksJwtVerifier
import io.github.ankushtripathi.common.security.jwt.JwtVerifier

private const val JWK_SET_URI = "https://idp.example.com/jwks"

class SecurityContextAutoConfigurationTest {
  private val contextRunner =
    WebApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(SecurityContextAutoConfiguration::class.java))

  @Test
  fun `registers the security context filter by default`() {
    contextRunner.withPropertyValues("common.security.jwk-set-uri=$JWK_SET_URI").run { context ->
      assertTrue(context.containsBean("securityContextFilter"))
      assertTrue(context.containsBean("currentPrincipalAccessor"))
    }
  }

  @Test
  fun `does not register the filter when common security enabled is false`() {
    contextRunner.withPropertyValues(
      "common.security.enabled=false",
      "common.security.jwk-set-uri=$JWK_SET_URI",
    ).run { context ->
      assertFalse(context.containsBean("securityContextFilter"))
    }
  }

  @Test
  fun `backs off when a user-defined filter bean already exists`() {
    contextRunner.withPropertyValues("common.security.jwk-set-uri=$JWK_SET_URI")
      .withUserConfiguration(CustomFilterConfiguration::class.java).run { context ->
        val filter = context.getBean(SecurityContextFilter::class.java)
        assertSame(CustomFilterConfiguration.customFilter, filter)
      }
  }

  @Test
  fun `defaults to a jwks verifier requiring a jwk-set-uri`() {
    contextRunner.withPropertyValues("common.security.jwk-set-uri=$JWK_SET_URI").run { context ->
      assertTrue(context.getBean(JwtVerifier::class.java) is JwksJwtVerifier)
    }
  }

  @Test
  fun `fails to start in jwks mode without a jwk-set-uri`() {
    contextRunner.run { context ->
      assertTrue(context.startupFailure != null)
    }
  }

  @Test
  fun `switches to a gateway-trusted verifier via verification-mode`() {
    contextRunner.withPropertyValues("common.security.verification-mode=gateway").run { context ->
      assertTrue(context.getBean(JwtVerifier::class.java) is GatewayTrustedJwtVerifier)
    }
  }

  @Test
  fun `backs off when a user-defined JwtVerifier bean already exists`() {
    contextRunner.withUserConfiguration(CustomVerifierConfiguration::class.java).run { context ->
      val verifier = context.getBean(JwtVerifier::class.java)
      assertSame(CustomVerifierConfiguration.customVerifier, verifier)
    }
  }

  @Configuration
  open class CustomFilterConfiguration {
    @Bean
    open fun securityContextFilter(): SecurityContextFilter = customFilter

    companion object {
      val customFilter: SecurityContextFilter =
        SecurityContextFilter(
          ThreadLocalCurrentPrincipalAccessor(),
          GatewayTrustedJwtVerifier("roles"),
        )
    }
  }

  @Configuration
  open class CustomVerifierConfiguration {
    @Bean
    open fun jwtVerifier(): JwtVerifier = customVerifier

    companion object {
      val customVerifier: JwtVerifier = GatewayTrustedJwtVerifier("roles")
    }
  }
}
