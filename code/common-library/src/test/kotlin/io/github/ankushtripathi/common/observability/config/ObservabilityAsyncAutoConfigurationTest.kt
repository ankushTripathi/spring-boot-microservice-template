package io.github.ankushtripathi.common.observability.config

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class ObservabilityAsyncAutoConfigurationTest {
  private val contextRunner =
    ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(ObservabilityAsyncAutoConfiguration::class.java))

  @Test
  fun `registers the mdc task decorator and executor customizer by default`() {
    contextRunner.run { context ->
      assertTrue(context.containsBean("mdcContextTaskDecorator"))
      assertTrue(context.containsBean("mdcThreadPoolTaskExecutorCustomizer"))
    }
  }

  @Test
  fun `does not register beans when async-context-propagation-enabled is false`() {
    contextRunner.withPropertyValues(
      "common.observability.async-context-propagation-enabled=false",
    ).run {
        context ->
      assertFalse(context.containsBean("mdcContextTaskDecorator"))
      assertFalse(context.containsBean("mdcThreadPoolTaskExecutorCustomizer"))
    }
  }
}
