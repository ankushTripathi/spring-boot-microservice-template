package io.github.ankushtripathi.common.observability.config

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.WebApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

import io.github.ankushtripathi.common.observability.context.SystemResourceSnapshotProvider
import io.github.ankushtripathi.common.observability.context.ThreadResourceMetricsRecorder
import io.github.ankushtripathi.common.observability.filter.RequestObservabilityFilter

class ObservabilityWebAutoConfigurationTest {
  private val contextRunner =
    WebApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(ObservabilityWebAutoConfiguration::class.java))

  @Test
  fun `registers the request observability filter by default`() {
    contextRunner.run { context ->
      assertTrue(context.containsBean("requestObservabilityFilter"))
    }
  }

  @Test
  fun `does not register the filter when request-filter-enabled is false`() {
    contextRunner.withPropertyValues("common.observability.request-filter-enabled=false").run {
        context ->
      assertFalse(context.containsBean("requestObservabilityFilter"))
    }
  }

  @Test
  fun `backs off when a user-defined filter bean already exists`() {
    contextRunner.withUserConfiguration(CustomFilterConfiguration::class.java).run { context ->
      val filter = context.getBean(RequestObservabilityFilter::class.java)
      assertSame(CustomFilterConfiguration.customFilter, filter)
    }
  }

  @Configuration
  open class CustomFilterConfiguration {
    @Bean
    open fun requestObservabilityFilter(): RequestObservabilityFilter = customFilter

    companion object {
      val customFilter: RequestObservabilityFilter =
        RequestObservabilityFilter(
          ThreadResourceMetricsRecorder(),
          SystemResourceSnapshotProvider(),
          true,
          false,
        )
    }
  }
}
