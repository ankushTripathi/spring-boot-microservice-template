package io.github.ankushtripathi.common.observability.context

private const val NANOS_PER_MILLISECOND = 1_000_000L
private const val BYTES_PER_KILOBYTE = 1024L
private const val UNSUPPORTED = -1L

/**
 * The change in wall-clock time, thread CPU time, and thread-allocated memory between two
 * [ThreadResourceSnapshot]s of the same thread. A value of `-1` in [cpuTimeMillis] or
 * [allocatedBytesKb] means that measurement was unsupported on the current JVM.
 */
data class ThreadResourceDelta(
  val durationMillis: Long,
  val cpuTimeMillis: Long,
  val allocatedBytesKb: Long,
)

fun computeDelta(
  start: ThreadResourceSnapshot,
  end: ThreadResourceSnapshot,
): ThreadResourceDelta {
  val durationMillis = (end.capturedAtNanos - start.capturedAtNanos) / NANOS_PER_MILLISECOND
  return ThreadResourceDelta(
    durationMillis = durationMillis,
    cpuTimeMillis =
      deltaOrUnsupported(start.cpuTimeNanos, end.cpuTimeNanos) {
        it / NANOS_PER_MILLISECOND
      },
    allocatedBytesKb =
      deltaOrUnsupported(start.allocatedBytes, end.allocatedBytes) {
        it / BYTES_PER_KILOBYTE
      },
  )
}

private fun deltaOrUnsupported(
  start: Long,
  end: Long,
  convert: (Long) -> Long,
): Long = if (start == UNSUPPORTED || end == UNSUPPORTED) UNSUPPORTED else convert(end - start)
