package io.github.ankushtripathi.common.observability.context

import java.lang.management.ManagementFactory
import java.lang.management.ThreadMXBean

import com.sun.management.ThreadMXBean as SunThreadMXBean

private const val UNSUPPORTED = -1L

/**
 * Captures per-thread CPU time and allocated-memory snapshots via the JVM's [ThreadMXBean],
 * feature-detecting the HotSpot-specific allocated-bytes measurement so it never throws on JVMs
 * where it is unavailable.
 */
class ThreadResourceMetricsRecorder(
  private val threadMxBean: ThreadMXBean = ManagementFactory.getThreadMXBean(),
) {
  private val sunThreadMxBean: SunThreadMXBean? =
    (threadMxBean as? SunThreadMXBean)?.also { bean ->
      if (bean.isThreadAllocatedMemorySupported && !bean.isThreadAllocatedMemoryEnabled) {
        bean.isThreadAllocatedMemoryEnabled = true
      }
    }

  fun snapshot(): ThreadResourceSnapshot {
    val threadId = Thread.currentThread().threadId()
    val cpuTimeNanos =
      if (threadMxBean.isCurrentThreadCpuTimeSupported) {
        threadMxBean.currentThreadCpuTime
      } else {
        UNSUPPORTED
      }
    val allocatedBytes =
      sunThreadMxBean
        ?.takeIf { it.isThreadAllocatedMemorySupported }
        ?.getThreadAllocatedBytes(threadId)
        ?: UNSUPPORTED
    return ThreadResourceSnapshot(
      threadId = threadId,
      capturedAtNanos = System.nanoTime(),
      cpuTimeNanos = cpuTimeNanos,
      allocatedBytes = allocatedBytes,
    )
  }
}
