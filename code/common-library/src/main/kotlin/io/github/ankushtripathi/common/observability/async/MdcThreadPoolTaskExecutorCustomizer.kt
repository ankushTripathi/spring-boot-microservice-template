package io.github.ankushtripathi.common.observability.async

import org.springframework.boot.task.ThreadPoolTaskExecutorCustomizer
import org.springframework.core.task.TaskDecorator
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor

/**
 * Installs MDC-propagating [TaskDecorator] onto Spring Boot's auto-configured
 * `applicationTaskExecutor`. This only reaches executors built through Boot's
 * `ThreadPoolTaskExecutorBuilder` - a hand-built `@Bean Executor` must wire the decorator in
 * manually.
 */
class MdcThreadPoolTaskExecutorCustomizer(
  private val taskDecorator: TaskDecorator,
) : ThreadPoolTaskExecutorCustomizer {
  override fun customize(taskExecutor: ThreadPoolTaskExecutor) {
    taskExecutor.setTaskDecorator(taskDecorator)
  }
}
