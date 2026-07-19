package io.github.ankushtripathi.common.observability.context

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ThreadResourceDeltaTest {
  @Test
  fun `computeDelta returns duration, cpu time and allocated bytes deltas`() {
    val start =
      ThreadResourceSnapshot(
        threadId = 1L,
        capturedAtNanos = 0L,
        cpuTimeNanos = 10_000_000L,
        allocatedBytes = 2048L,
      )
    val end =
      ThreadResourceSnapshot(
        threadId = 1L,
        capturedAtNanos = 50_000_000L,
        cpuTimeNanos = 15_000_000L,
        allocatedBytes = 4096L,
      )

    val delta = computeDelta(start, end)

    assertEquals(50L, delta.durationMillis)
    assertEquals(5L, delta.cpuTimeMillis)
    assertEquals(2L, delta.allocatedBytesKb)
  }

  @Test
  fun `computeDelta propagates unsupported sentinel for cpu time when a snapshot is unsupported`() {
    val start =
      ThreadResourceSnapshot(
        threadId = 1L,
        capturedAtNanos = 0L,
        cpuTimeNanos = -1L,
        allocatedBytes = 100L,
      )
    val end =
      ThreadResourceSnapshot(
        threadId = 1L,
        capturedAtNanos = 1_000L,
        cpuTimeNanos = 500L,
        allocatedBytes = 200L,
      )

    val delta = computeDelta(start, end)

    assertEquals(-1L, delta.cpuTimeMillis)
  }

  @Test
  fun `computeDelta propagates unsupported sentinel for allocated bytes when unsupported`() {
    val start =
      ThreadResourceSnapshot(
        threadId = 1L,
        capturedAtNanos = 0L,
        cpuTimeNanos = 100L,
        allocatedBytes = -1L,
      )
    val end =
      ThreadResourceSnapshot(
        threadId = 1L,
        capturedAtNanos = 1_000L,
        cpuTimeNanos = 500L,
        allocatedBytes = 200L,
      )

    val delta = computeDelta(start, end)

    assertEquals(-1L, delta.allocatedBytesKb)
  }
}
