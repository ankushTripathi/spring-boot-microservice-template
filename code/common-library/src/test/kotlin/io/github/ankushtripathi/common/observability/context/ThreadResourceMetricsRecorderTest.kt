package io.github.ankushtripathi.common.observability.context

import java.lang.management.ThreadMXBean

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import io.mockk.every
import io.mockk.mockk

class ThreadResourceMetricsRecorderTest {
  @Test
  fun `snapshot on the JVM thread MXBean returns non-negative values or unsupported sentinel`() {
    val recorder = ThreadResourceMetricsRecorder()

    val snapshot = recorder.snapshot()

    assertTrue(snapshot.cpuTimeNanos >= 0L || snapshot.cpuTimeNanos == -1L)
    assertTrue(snapshot.allocatedBytes >= 0L || snapshot.allocatedBytes == -1L)
    assertTrue(snapshot.capturedAtNanos > 0L)
  }

  @Test
  fun `snapshot returns unsupported sentinel for cpu time when the JVM does not support it`() {
    val threadMxBean = mockk<ThreadMXBean>()
    every { threadMxBean.isCurrentThreadCpuTimeSupported } returns false
    val recorder = ThreadResourceMetricsRecorder(threadMxBean)

    val snapshot = recorder.snapshot()

    assertEquals(-1L, snapshot.cpuTimeNanos)
    assertEquals(-1L, snapshot.allocatedBytes)
  }
}
