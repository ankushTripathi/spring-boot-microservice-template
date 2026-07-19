package io.github.ankushtripathi.common.observability.context

/**
 * A point-in-time reading of one thread's CPU time and allocated bytes, used together with a
 * second snapshot to compute a [ThreadResourceDelta] for a unit of work on that thread. A value
 * of `-1` in [cpuTimeNanos] or [allocatedBytes] means that measurement is unsupported on the
 * current JVM.
 */
data class ThreadResourceSnapshot(
  val threadId: Long,
  val capturedAtNanos: Long,
  val cpuTimeNanos: Long,
  val allocatedBytes: Long,
)
