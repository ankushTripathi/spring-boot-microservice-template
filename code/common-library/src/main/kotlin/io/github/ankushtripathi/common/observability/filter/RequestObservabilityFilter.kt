package io.github.ankushtripathi.common.observability.filter

import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.web.filter.OncePerRequestFilter

import io.github.ankushtripathi.common.observability.context.RequestObservabilityMdcKeys
import io.github.ankushtripathi.common.observability.context.SystemResourceSnapshotProvider
import io.github.ankushtripathi.common.observability.context.ThreadResourceMetricsRecorder
import io.github.ankushtripathi.common.observability.context.ThreadResourceSnapshot
import io.github.ankushtripathi.common.observability.context.computeDelta
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import net.logstash.logback.argument.StructuredArguments.kv

private const val UNSUPPORTED = -1L
private const val UNSUPPORTED_PCT = -1.0

/**
 * Enriches MDC with request context and logs one structured "request completed" line per
 * request carrying wall-clock duration plus thread-level CPU/allocation deltas, and optional
 * supplementary system-wide load figures. Registered to run after Micrometer Tracing's own
 * filter, so `traceId`/`spanId` are already present in MDC by the time this filter runs.
 */
class RequestObservabilityFilter(
  private val resourceMetricsRecorder: ThreadResourceMetricsRecorder,
  private val systemResourceSnapshotProvider: SystemResourceSnapshotProvider,
  private val resourceMetricsEnabled: Boolean,
  private val systemMetricsEnabled: Boolean,
) : OncePerRequestFilter() {
  private val log = LoggerFactory.getLogger(RequestObservabilityFilter::class.java)

  override fun doFilterInternal(
    request: HttpServletRequest,
    response: HttpServletResponse,
    filterChain: FilterChain,
  ) {
    MDC.put(RequestObservabilityMdcKeys.HTTP_METHOD, request.method)
    MDC.put(RequestObservabilityMdcKeys.HTTP_PATH, request.requestURI)
    val startSnapshot = if (resourceMetricsEnabled) resourceMetricsRecorder.snapshot() else null
    try {
      filterChain.doFilter(request, response)
    } finally {
      logRequestCompleted(response, startSnapshot)
      MDC.remove(RequestObservabilityMdcKeys.HTTP_METHOD)
      MDC.remove(RequestObservabilityMdcKeys.HTTP_PATH)
    }
  }

  // http.method/http.path are not passed as arguments here - they're already in MDC (set above)
  // and LogstashEncoder includes MDC entries as JSON fields automatically, so adding them again
  // here would just duplicate the keys in the log line.
  private fun logRequestCompleted(
    response: HttpServletResponse,
    startSnapshot: ThreadResourceSnapshot?,
  ) {
    val delta = startSnapshot?.let { computeDelta(it, resourceMetricsRecorder.snapshot()) }
    val cpuLoadPct =
      if (systemMetricsEnabled) systemResourceSnapshotProvider.cpuLoadPct() else UNSUPPORTED_PCT
    val heapUsedPct =
      if (systemMetricsEnabled) systemResourceSnapshotProvider.heapUsedPct() else UNSUPPORTED_PCT
    log.info(
      "http request completed",
      kv("http.status", response.status),
      kv("request.durationMs", delta?.durationMillis ?: UNSUPPORTED),
      kv("request.cpuTimeMs", delta?.cpuTimeMillis ?: UNSUPPORTED),
      kv("request.allocatedBytesKb", delta?.allocatedBytesKb ?: UNSUPPORTED),
      kv("system.cpuLoadPct", cpuLoadPct),
      kv("system.heapUsedPct", heapUsedPct),
    )
  }
}
