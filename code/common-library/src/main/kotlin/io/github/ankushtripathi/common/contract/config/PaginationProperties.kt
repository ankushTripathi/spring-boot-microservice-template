package io.github.ankushtripathi.common.contract.config

import org.springframework.boot.context.properties.ConfigurationProperties

private const val DEFAULT_MAX_PAGE_SIZE = 100

/**
 * Toggles for the pagination auto-configuration shipped by common-library. [maxPageSize]
 * defaults to a stricter value than Spring Boot's own `spring.data.web.pageable.max-page-size`
 * default of 2000.
 */
@ConfigurationProperties(prefix = "common.contract.pagination")
data class PaginationProperties(val maxPageSize: Int = DEFAULT_MAX_PAGE_SIZE)
