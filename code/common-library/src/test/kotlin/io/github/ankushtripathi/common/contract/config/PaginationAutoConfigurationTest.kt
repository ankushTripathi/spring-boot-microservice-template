package io.github.ankushtripathi.common.contract.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.web.PageableHandlerMethodArgumentResolver
import org.springframework.data.web.PageableHandlerMethodArgumentResolverSupport
import org.springframework.data.web.config.PageableHandlerMethodArgumentResolverCustomizer

class PaginationAutoConfigurationTest {
  private val contextRunner =
    ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(PaginationAutoConfiguration::class.java))

  @Test
  fun `registers the max page size customizer by default`() {
    contextRunner.run { context ->
      assertTrue(context.containsBean("pageableMaxSizeCustomizer"))
    }
  }

  @Test
  fun `applies the configured max page size to the resolver`() {
    contextRunner.run { context ->
      val customizer =
        context.getBean(
          PageableHandlerMethodArgumentResolverCustomizer::class.java,
        )
      val resolver = PageableHandlerMethodArgumentResolver()

      customizer.customize(resolver)

      // getMaxPageSize() is protected - Spring Data provides no public accessor, so this
      // reflects into it to verify the configured value actually reached the resolver.
      val getMaxPageSize =
        PageableHandlerMethodArgumentResolverSupport::class.java
          .getDeclaredMethod("getMaxPageSize")
          .apply { isAccessible = true }

      assertEquals(100, getMaxPageSize.invoke(resolver))
    }
  }

  @Test
  fun `backs off when a user-defined customizer bean already exists`() {
    contextRunner.withUserConfiguration(CustomCustomizerConfiguration::class.java).run {
        context ->
      val customizer =
        context.getBean(
          PageableHandlerMethodArgumentResolverCustomizer::class.java,
        )
      assertSame(CustomCustomizerConfiguration.custom, customizer)
    }
  }

  @Configuration
  open class CustomCustomizerConfiguration {
    @Bean
    open fun pageableMaxSizeCustomizer(): PageableHandlerMethodArgumentResolverCustomizer = custom

    companion object {
      val custom: PageableHandlerMethodArgumentResolverCustomizer =
        PageableHandlerMethodArgumentResolverCustomizer { }
    }
  }
}
