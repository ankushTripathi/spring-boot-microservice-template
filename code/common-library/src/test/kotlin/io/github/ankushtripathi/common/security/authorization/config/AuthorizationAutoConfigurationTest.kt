package io.github.ankushtripathi.common.security.authorization.config

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

import io.github.ankushtripathi.common.security.authorization.AuthorizationInterceptor
import io.github.ankushtripathi.common.security.config.SecurityContextAutoConfiguration
import io.github.ankushtripathi.common.security.context.ThreadLocalCurrentPrincipalAccessor

private const val JWK_SET_URI = "https://idp.example.com/jwks"

class AuthorizationAutoConfigurationTest {
  private val contextRunner =
    WebApplicationContextRunner()
      .withConfiguration(
        AutoConfigurations.of(
          SecurityContextAutoConfiguration::class.java,
          AuthorizationAutoConfiguration::class.java,
        ),
      )
      .withPropertyValues("common.security.jwk-set-uri=$JWK_SET_URI")

  @Test
  fun `registers the authorization interceptor by default`() {
    contextRunner.run { context ->
      assertTrue(context.containsBean("authorizationInterceptor"))
      assertTrue(context.containsBean("authorizationWebMvcConfigurer"))
    }
  }

  @Test
  fun `does not register the interceptor when authorization is disabled`() {
    contextRunner.withPropertyValues("common.security.authorization.enabled=false").run { context ->
      assertFalse(context.containsBean("authorizationInterceptor"))
      assertFalse(context.containsBean("authorizationWebMvcConfigurer"))
    }
  }

  @Test
  fun `still registers the interceptor when security-context resolution itself is disabled`() {
    contextRunner.withPropertyValues("common.security.enabled=false").run { context ->
      assertTrue(context.containsBean("authorizationInterceptor"))
    }
  }

  @Test
  fun `defaults to a permit-all policy`() {
    contextRunner.run { context ->
      val properties = context.getBean(AuthorizationProperties::class.java)
      assertTrue(properties.defaultPolicy == DefaultPolicy.PERMIT_ALL)
    }
  }

  @Test
  fun `backs off when a user-defined interceptor bean already exists`() {
    contextRunner.withUserConfiguration(CustomInterceptorConfiguration::class.java).run { context ->
      val interceptor = context.getBean(AuthorizationInterceptor::class.java)
      assertSame(CustomInterceptorConfiguration.customInterceptor, interceptor)
    }
  }

  @Configuration
  open class CustomInterceptorConfiguration {
    @Bean
    open fun authorizationInterceptor(): AuthorizationInterceptor = customInterceptor

    companion object {
      val customInterceptor: AuthorizationInterceptor =
        AuthorizationInterceptor(ThreadLocalCurrentPrincipalAccessor(), AuthorizationProperties())
    }
  }
}
