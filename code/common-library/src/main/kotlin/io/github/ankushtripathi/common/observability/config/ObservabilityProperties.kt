package io.github.ankushtripathi.common.observability.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Toggles for the observability auto-configuration shipped by common-library.
 */
@ConfigurationProperties(prefix = "common.observability")
data class ObservabilityProperties(
  val requestFilterEnabled: Boolean = true,
  val resourceMetricsEnabled: Boolean = true,
  val systemMetricsEnabled: Boolean = false,
  val asyncContextPropagationEnabled: Boolean = true,
)
