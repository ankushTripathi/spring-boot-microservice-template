package io.github.ankushtripathi.common.observability.config

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.core.Ordered

import io.github.ankushtripathi.common.observability.context.SystemResourceSnapshotProvider
import io.github.ankushtripathi.common.observability.context.ThreadResourceMetricsRecorder
import io.github.ankushtripathi.common.observability.filter.RequestObservabilityFilter
import jakarta.servlet.Servlet

private const val FILTER_ORDER_OFFSET = 10

/**
 * Auto-configures the request observability filter: MDC enrichment, per-request resource
 * metrics, and the structured "request completed" log line. Registered to run after
 * Micrometer Tracing's own observation filter so `traceId`/`spanId` are already in MDC by the
 * time this filter runs.
 */
@AutoConfiguration
@ConditionalOnClass(Servlet::class)
@EnableConfigurationProperties(ObservabilityProperties::class)
class ObservabilityWebAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  fun threadResourceMetricsRecorder(): ThreadResourceMetricsRecorder =
    ThreadResourceMetricsRecorder()

  @Bean
  @ConditionalOnMissingBean
  fun systemResourceSnapshotProvider(): SystemResourceSnapshotProvider =
    SystemResourceSnapshotProvider()

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
    prefix = "common.observability",
    name = ["request-filter-enabled"],
    matchIfMissing = true,
  )
  fun requestObservabilityFilter(
    properties: ObservabilityProperties,
    resourceMetricsRecorder: ThreadResourceMetricsRecorder,
    systemResourceSnapshotProvider: SystemResourceSnapshotProvider,
  ): RequestObservabilityFilter =
    RequestObservabilityFilter(
      resourceMetricsRecorder,
      systemResourceSnapshotProvider,
      properties.resourceMetricsEnabled,
      properties.systemMetricsEnabled,
    )

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
    prefix = "common.observability",
    name = ["request-filter-enabled"],
    matchIfMissing = true,
  )
  fun requestObservabilityFilterRegistration(
    filter: RequestObservabilityFilter,
  ): FilterRegistrationBean<RequestObservabilityFilter> {
    val registration = FilterRegistrationBean(filter)
    registration.order = Ordered.HIGHEST_PRECEDENCE + FILTER_ORDER_OFFSET
    return registration
  }
}
