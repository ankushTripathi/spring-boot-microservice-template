package io.github.ankushtripathi.common.client.config

import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

import io.github.ankushtripathi.common.client.interceptor.ResilienceClientHttpRequestInterceptor
import io.github.ankushtripathi.common.security.config.SecurityContextAutoConfiguration
import io.github.resilience4j.bulkhead.BulkheadRegistry
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import io.github.resilience4j.retry.RetryRegistry

class ClientAutoConfigurationTest {
  private val contextRunner =
    WebApplicationContextRunner()
      .withConfiguration(
        AutoConfigurations.of(
          ClientAutoConfiguration::class.java,
          SecurityContextAutoConfiguration::class.java,
          JacksonAutoConfiguration::class.java,
        ),
      )
      .withPropertyValues("common.security.jwk-set-uri=https://idp.example.com/jwks")

  @Test
  fun `registers the client beans by default`() {
    contextRunner.run { context ->
      assertTrue(context.containsBean("clientCircuitBreakerRegistry"))
      assertTrue(context.containsBean("clientBulkheadRegistry"))
      assertTrue(context.containsBean("clientRetryRegistry"))
      assertTrue(context.containsBean("resilienceClientHttpRequestInterceptor"))
      assertTrue(context.containsBean("authPropagationClientHttpRequestInterceptor"))
      assertTrue(context.containsBean("loggingClientHttpRequestInterceptor"))
      assertTrue(context.containsBean("downstreamErrorTranslator"))
      assertTrue(context.containsBean("clientRestClientCustomizer"))
    }
  }

  @Test
  fun `backs off the resilience interceptor when a user-defined bean already exists`() {
    contextRunner.withUserConfiguration(
      CustomResilienceInterceptorConfiguration::class.java,
    ).run {
        context ->
      val interceptor = context.getBean(ResilienceClientHttpRequestInterceptor::class.java)
      assertSame(CustomResilienceInterceptorConfiguration.custom, interceptor)
    }
  }

  @Configuration
  open class CustomResilienceInterceptorConfiguration {
    @Bean
    open fun resilienceClientHttpRequestInterceptor(): ResilienceClientHttpRequestInterceptor =
      custom

    companion object {
      val custom: ResilienceClientHttpRequestInterceptor =
        ResilienceClientHttpRequestInterceptor(
          CircuitBreakerRegistry.ofDefaults(),
          BulkheadRegistry.ofDefaults(),
          RetryRegistry.ofDefaults(),
          emptySet(),
        )
    }
  }
}
