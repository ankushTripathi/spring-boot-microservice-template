package io.github.ankushtripathi.common.contract.config

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.data.web.PageableHandlerMethodArgumentResolver
import org.springframework.data.web.config.PageableHandlerMethodArgumentResolverCustomizer

/**
 * Auto-configures a stricter default max page size for every `Pageable`-bound controller
 * parameter, via Spring Data's own supported customizer extension point rather than a
 * competing resolver.
 */
@AutoConfiguration
@ConditionalOnClass(PageableHandlerMethodArgumentResolver::class)
@EnableConfigurationProperties(PaginationProperties::class)
class PaginationAutoConfiguration {
  @Bean
  @ConditionalOnMissingBean
  fun pageableMaxSizeCustomizer(
    properties: PaginationProperties,
  ): PageableHandlerMethodArgumentResolverCustomizer =
    PageableHandlerMethodArgumentResolverCustomizer {
      it.setMaxPageSize(
        properties.maxPageSize,
      )
    }
}
