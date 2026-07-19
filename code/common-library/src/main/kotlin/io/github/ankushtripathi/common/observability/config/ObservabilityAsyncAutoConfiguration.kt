package io.github.ankushtripathi.common.observability.config

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.task.ThreadPoolTaskExecutorCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.core.task.TaskDecorator

import io.github.ankushtripathi.common.observability.async.MdcContextTaskDecorator
import io.github.ankushtripathi.common.observability.async.MdcThreadPoolTaskExecutorCustomizer

/**
 * Auto-configures MDC propagation into `@Async` work executed on Spring Boot's
 * auto-configured `applicationTaskExecutor`.
 */
@AutoConfiguration
@EnableConfigurationProperties(ObservabilityProperties::class)
@ConditionalOnProperty(
  prefix = "common.observability",
  name = ["async-context-propagation-enabled"],
  matchIfMissing = true,
)
class ObservabilityAsyncAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  fun mdcContextTaskDecorator(): TaskDecorator = MdcContextTaskDecorator()

  @Bean
  @ConditionalOnMissingBean
  fun mdcThreadPoolTaskExecutorCustomizer(
    taskDecorator: TaskDecorator,
  ): ThreadPoolTaskExecutorCustomizer = MdcThreadPoolTaskExecutorCustomizer(taskDecorator)
}
