package io.github.ankushtripathi.common.openapi.config

import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springdoc.core.customizers.GlobalOpenApiCustomizer
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

class OpenApiAutoConfigurationTest {
  private val contextRunner =
    ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(OpenApiAutoConfiguration::class.java))

  @Test
  fun `registers the common OpenAPI customizer by default`() {
    contextRunner.run { context ->
      assertTrue(context.containsBean("commonOpenApiCustomizer"))
    }
  }

  @Test
  fun `backs off when a user-defined customizer bean already exists`() {
    contextRunner.withUserConfiguration(CustomCustomizerConfiguration::class.java).run {
        context ->
      val customizer = context.getBean(GlobalOpenApiCustomizer::class.java)
      assertSame(CustomCustomizerConfiguration.custom, customizer)
    }
  }

  @Configuration
  open class CustomCustomizerConfiguration {
    @Bean
    open fun commonOpenApiCustomizer(): GlobalOpenApiCustomizer = custom

    companion object {
      val custom: GlobalOpenApiCustomizer = GlobalOpenApiCustomizer { }
    }
  }
}
