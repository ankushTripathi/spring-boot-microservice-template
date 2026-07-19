package io.github.ankushtripathi.common.observability.async

import org.slf4j.MDC
import org.springframework.core.task.TaskDecorator

/**
 * Copies the submitting thread's MDC context map onto the worker thread for the duration of an
 * `@Async` task, restoring whatever MDC state the worker thread had beforehand afterward. This
 * copies already-populated MDC string values (including `traceId`/`spanId`) - it is not true
 * OpenTelemetry context propagation, so a span started inside the task will not be a child of
 * the submitting thread's span.
 */
class MdcContextTaskDecorator : TaskDecorator {
  override fun decorate(runnable: Runnable): Runnable {
    val capturedContext = MDC.getCopyOfContextMap()
    return Runnable {
      val previousContext = MDC.getCopyOfContextMap()
      applyContext(capturedContext)
      try {
        runnable.run()
      } finally {
        applyContext(previousContext)
      }
    }
  }

  private fun applyContext(context: Map<String, String>?) {
    if (context == null) MDC.clear() else MDC.setContextMap(context)
  }
}
