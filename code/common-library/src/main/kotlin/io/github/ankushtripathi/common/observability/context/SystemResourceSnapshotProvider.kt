package io.github.ankushtripathi.common.observability.context

import java.lang.management.ManagementFactory
import java.lang.management.MemoryMXBean

import com.sun.management.OperatingSystemMXBean as SunOperatingSystemMXBean

private const val UNSUPPORTED_PCT = -1.0
private const val PERCENT_MULTIPLIER = 100.0

private fun defaultCpuLoad(): Double {
  val osBean = ManagementFactory.getOperatingSystemMXBean() as? SunOperatingSystemMXBean
  return osBean?.cpuLoad ?: UNSUPPORTED_PCT
}

/**
 * Supplementary, process-wide (not per-request) CPU load and heap usage, reported as
 * percentages. These are context for correlating system load with slow requests - they are
 * never attributable to a single request and must be kept namespaced separately from
 * [ThreadResourceDelta]'s request-scoped fields.
 */
class SystemResourceSnapshotProvider(
  private val memoryMxBean: MemoryMXBean = ManagementFactory.getMemoryMXBean(),
  private val cpuLoadSupplier: () -> Double = ::defaultCpuLoad,
) {
  fun cpuLoadPct(): Double {
    val load = cpuLoadSupplier()
    return if (load < 0) UNSUPPORTED_PCT else load * PERCENT_MULTIPLIER
  }

  fun heapUsedPct(): Double {
    val usage = memoryMxBean.heapMemoryUsage
    if (usage.max <= 0) return UNSUPPORTED_PCT
    return usage.used.toDouble() / usage.max.toDouble() * PERCENT_MULTIPLIER
  }
}
