package io.github.ankushtripathi.common.client.config

import java.time.Duration

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.AutoConfigureAfter
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings
import org.springframework.boot.web.client.RestClientCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.http.HttpStatusCode
import com.fasterxml.jackson.databind.ObjectMapper

import io.github.ankushtripathi.common.client.error.DownstreamErrorTranslator
import io.github.ankushtripathi.common.client.interceptor.AuthPropagationClientHttpRequestInterceptor
import io.github.ankushtripathi.common.client.interceptor.LoggingClientHttpRequestInterceptor
import io.github.ankushtripathi.common.client.interceptor.ResilienceClientHttpRequestInterceptor
import io.github.ankushtripathi.common.security.CurrentPrincipalAccessor
import io.github.ankushtripathi.common.security.config.SecurityContextAutoConfiguration
import io.github.resilience4j.bulkhead.BulkheadConfig
import io.github.resilience4j.bulkhead.BulkheadRegistry
import io.github.resilience4j.circuitbreaker.CircuitBreaker
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry
import io.github.resilience4j.retry.RetryConfig
import io.github.resilience4j.retry.RetryRegistry

/**
 * Auto-configures the standard outbound HTTP client wrapper: per-downstream-host circuit
 * breaker/bulkhead (with retry for safe methods only), structured logging, auth propagation to
 * trusted hosts, and downstream `ErrorResponse` translation - contributed to Spring Boot's own
 * auto-configured `RestClient.Builder` via a [RestClientCustomizer], not a competing builder
 * bean, so tracing (already auto-instrumented by Spring Boot when Micrometer Tracing is present)
 * keeps working unmodified.
 */
@AutoConfiguration
@ConditionalOnClass(CircuitBreaker::class)
@AutoConfigureAfter(SecurityContextAutoConfiguration::class, JacksonAutoConfiguration::class)
@EnableConfigurationProperties(ClientProperties::class)
class ClientAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  fun clientCircuitBreakerRegistry(properties: ClientProperties): CircuitBreakerRegistry {
    val resilience = properties.resilience
    val config =
      CircuitBreakerConfig.custom()
        .failureRateThreshold(resilience.circuitBreakerFailureRateThreshold)
        .slidingWindowSize(resilience.circuitBreakerSlidingWindowSize)
        .waitDurationInOpenState(
          Duration.ofSeconds(resilience.circuitBreakerWaitDurationInOpenStateSeconds),
        )
        .build()
    return CircuitBreakerRegistry.of(config)
  }

  @Bean
  @ConditionalOnMissingBean
  fun clientBulkheadRegistry(properties: ClientProperties): BulkheadRegistry {
    val config =
      BulkheadConfig.custom()
        .maxConcurrentCalls(properties.resilience.bulkheadMaxConcurrentCalls)
        .build()
    return BulkheadRegistry.of(config)
  }

  @Bean
  @ConditionalOnMissingBean
  fun clientRetryRegistry(properties: ClientProperties): RetryRegistry {
    val resilience = properties.resilience
    val config =
      RetryConfig.custom<Any>()
        .maxAttempts(resilience.retryMaxAttempts)
        .waitDuration(Duration.ofMillis(resilience.retryWaitDurationMillis))
        .build()
    return RetryRegistry.of(config)
  }

  @Bean
  @ConditionalOnMissingBean
  fun resilienceClientHttpRequestInterceptor(
    circuitBreakerRegistry: CircuitBreakerRegistry,
    bulkheadRegistry: BulkheadRegistry,
    retryRegistry: RetryRegistry,
    properties: ClientProperties,
  ): ResilienceClientHttpRequestInterceptor =
    ResilienceClientHttpRequestInterceptor(
      circuitBreakerRegistry,
      bulkheadRegistry,
      retryRegistry,
      properties.resilience.retryableMethods,
    )

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnBean(CurrentPrincipalAccessor::class)
  fun authPropagationClientHttpRequestInterceptor(
    accessor: CurrentPrincipalAccessor,
    properties: ClientProperties,
  ): AuthPropagationClientHttpRequestInterceptor =
    AuthPropagationClientHttpRequestInterceptor(
      accessor,
      properties.authPropagation.trustedHosts,
    )

  @Bean
  @ConditionalOnMissingBean
  fun loggingClientHttpRequestInterceptor(
    properties: ClientProperties,
  ): LoggingClientHttpRequestInterceptor =
    LoggingClientHttpRequestInterceptor(properties.logging.headerAllowlist)

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnBean(ObjectMapper::class)
  fun downstreamErrorTranslator(objectMapper: ObjectMapper): DownstreamErrorTranslator =
    DownstreamErrorTranslator(objectMapper)

  @Bean
  fun clientRestClientCustomizer(
    properties: ClientProperties,
    resilienceInterceptor: ResilienceClientHttpRequestInterceptor,
    authPropagationInterceptor: AuthPropagationClientHttpRequestInterceptor?,
    loggingInterceptor: LoggingClientHttpRequestInterceptor,
    errorTranslator: DownstreamErrorTranslator?,
  ): RestClientCustomizer =
    RestClientCustomizer { builder ->
      val requestFactory =
        ClientHttpRequestFactoryBuilder.detect().build(
          ClientHttpRequestFactorySettings.defaults()
            .withConnectTimeout(Duration.ofMillis(properties.connectTimeoutMillis))
            .withReadTimeout(Duration.ofMillis(properties.readTimeoutMillis)),
        )
      builder.requestFactory(requestFactory)
      builder.requestInterceptor(resilienceInterceptor)
      authPropagationInterceptor?.let { builder.requestInterceptor(it) }
      builder.requestInterceptor(loggingInterceptor)
      errorTranslator?.let { builder.defaultStatusHandler(HttpStatusCode::isError, it) }
    }
}
