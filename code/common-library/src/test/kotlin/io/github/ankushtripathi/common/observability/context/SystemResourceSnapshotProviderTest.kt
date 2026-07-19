package io.github.ankushtripathi.common.observability.context

import java.lang.management.MemoryMXBean
import java.lang.management.MemoryUsage

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import io.mockk.every
import io.mockk.mockk

class SystemResourceSnapshotProviderTest {
  @Test
  fun `cpuLoadPct returns a plausible percentage on the real JVM or the unsupported sentinel`() {
    val provider = SystemResourceSnapshotProvider()

    val cpuLoadPct = provider.cpuLoadPct()

    assertTrue(cpuLoadPct == -1.0 || cpuLoadPct in 0.0..100.0)
  }

  @Test
  fun `cpuLoadPct returns unsupported sentinel when the cpu load reading is negative`() {
    val provider = SystemResourceSnapshotProvider(cpuLoadSupplier = { -1.0 })

    assertEquals(-1.0, provider.cpuLoadPct())
  }

  @Test
  fun `cpuLoadPct converts a fractional load into a percentage`() {
    val provider = SystemResourceSnapshotProvider(cpuLoadSupplier = { 0.42 })

    assertEquals(42.0, provider.cpuLoadPct())
  }

  @Test
  fun `heapUsedPct returns unsupported sentinel when max heap is unbounded`() {
    val memoryMxBean = mockk<MemoryMXBean>()
    every { memoryMxBean.heapMemoryUsage } returns MemoryUsage(0L, 100L, 200L, -1L)
    val provider = SystemResourceSnapshotProvider(memoryMxBean = memoryMxBean)

    assertEquals(-1.0, provider.heapUsedPct())
  }

  @Test
  fun `heapUsedPct computes used over max as a percentage`() {
    val memoryMxBean = mockk<MemoryMXBean>()
    every { memoryMxBean.heapMemoryUsage } returns MemoryUsage(0L, 50L, 100L, 200L)
    val provider = SystemResourceSnapshotProvider(memoryMxBean = memoryMxBean)

    assertEquals(25.0, provider.heapUsedPct())
  }
}
