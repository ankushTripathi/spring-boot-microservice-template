package io.github.ankushtripathi.common.observability.filter

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.slf4j.MDC
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

import io.github.ankushtripathi.common.observability.context.RequestObservabilityMdcKeys
import io.github.ankushtripathi.common.observability.context.SystemResourceSnapshotProvider
import io.github.ankushtripathi.common.observability.context.ThreadResourceMetricsRecorder
import io.github.ankushtripathi.common.observability.context.ThreadResourceSnapshot
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import jakarta.servlet.FilterChain

class RequestObservabilityFilterTest {
  private val resourceMetricsRecorder = mockk<ThreadResourceMetricsRecorder>()
  private val systemResourceSnapshotProvider = mockk<SystemResourceSnapshotProvider>()

  private fun filter(resourceMetricsEnabled: Boolean = true) =
    RequestObservabilityFilter(
      resourceMetricsRecorder,
      systemResourceSnapshotProvider,
      resourceMetricsEnabled,
      false,
    )

  @Test
  fun `doFilterInternal puts http method and path into MDC and removes them after`() {
    every { resourceMetricsRecorder.snapshot() } returns ThreadResourceSnapshot(1L, 0L, 0L, 0L)
    val request = MockHttpServletRequest("GET", "/api/things")
    val response = MockHttpServletResponse()
    var methodDuringChain: String? = null
    var pathDuringChain: String? = null
    val chain =
      FilterChain { _, _ ->
        methodDuringChain = MDC.get(RequestObservabilityMdcKeys.HTTP_METHOD)
        pathDuringChain = MDC.get(RequestObservabilityMdcKeys.HTTP_PATH)
      }

    filter().doFilter(request, response, chain)

    assertEquals("GET", methodDuringChain)
    assertEquals("/api/things", pathDuringChain)
    assertNull(MDC.get(RequestObservabilityMdcKeys.HTTP_METHOD))
    assertNull(MDC.get(RequestObservabilityMdcKeys.HTTP_PATH))
  }

  @Test
  fun `doFilterInternal cleans up MDC even when the chain throws`() {
    every { resourceMetricsRecorder.snapshot() } returns ThreadResourceSnapshot(1L, 0L, 0L, 0L)
    val request = MockHttpServletRequest("GET", "/api/things")
    val response = MockHttpServletResponse()
    val chain = FilterChain { _, _ -> throw IllegalStateException("boom") }

    assertThrows(IllegalStateException::class.java) {
      filter().doFilter(request, response, chain)
    }

    assertNull(MDC.get(RequestObservabilityMdcKeys.HTTP_METHOD))
    assertNull(MDC.get(RequestObservabilityMdcKeys.HTTP_PATH))
  }

  @Test
  fun `doFilterInternal skips resource snapshotting when resource metrics are disabled`() {
    val request = MockHttpServletRequest("GET", "/api/things")
    val response = MockHttpServletResponse()
    val chain = FilterChain { _, _ -> }

    filter(resourceMetricsEnabled = false).doFilter(request, response, chain)

    verify(exactly = 0) { resourceMetricsRecorder.snapshot() }
  }
}
