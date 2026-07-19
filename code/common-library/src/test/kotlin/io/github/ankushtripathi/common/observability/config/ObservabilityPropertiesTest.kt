package io.github.ankushtripathi.common.observability.config

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ObservabilityPropertiesTest {
  @Test
  fun `defaults enable request filter, metrics and async propagation but not system metrics`() {
    val properties = ObservabilityProperties()

    assertTrue(properties.requestFilterEnabled)
    assertTrue(properties.resourceMetricsEnabled)
    assertFalse(properties.systemMetricsEnabled)
    assertTrue(properties.asyncContextPropagationEnabled)
  }
}
