package io.github.ankushtripathi.common.exception.config

import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner

import io.github.ankushtripathi.common.exception.handler.GlobalExceptionHandler
import io.github.ankushtripathi.common.exception.mapper.ExceptionMappingRegistry
import io.github.ankushtripathi.common.exception.mapper.SqlExceptionMapper

class ExceptionHandlingAutoConfigurationTest {
  private val contextRunner =
    ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(ExceptionHandlingAutoConfiguration::class.java))

  @Test
  fun `registers the exception handling beans`() {
    contextRunner.run { context ->
      assertNotNull(context.getBean(SqlExceptionMapper::class.java))
      assertNotNull(context.getBean(ExceptionMappingRegistry::class.java))
      assertNotNull(context.getBean(GlobalExceptionHandler::class.java))
    }
  }
}
