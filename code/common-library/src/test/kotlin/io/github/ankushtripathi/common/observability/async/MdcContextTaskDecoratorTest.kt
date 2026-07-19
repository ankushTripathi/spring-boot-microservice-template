package io.github.ankushtripathi.common.observability.async

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.slf4j.MDC

class MdcContextTaskDecoratorTest {
  @Test
  fun `decorate propagates the submitting thread's MDC onto the worker thread`() {
    MDC.put("traceId", "trace-1")
    var observedTraceId: String? = null
    val decorated =
      MdcContextTaskDecorator().decorate {
        observedTraceId = MDC.get("traceId")
      }

    val worker = Thread(decorated)
    worker.start()
    worker.join()
    MDC.clear()

    assertEquals("trace-1", observedTraceId)
  }

  @Test
  fun `decorate restores the worker thread's own prior MDC state after running`() {
    MDC.put("traceId", "trace-1")
    val decorated = MdcContextTaskDecorator().decorate { }
    var workerOnlyAfterRun: String? = null
    var traceIdAfterRun: String? = null

    val worker =
      Thread {
        MDC.put("workerOnly", "worker-value")
        decorated.run()
        workerOnlyAfterRun = MDC.get("workerOnly")
        traceIdAfterRun = MDC.get("traceId")
      }
    worker.start()
    worker.join()
    MDC.clear()

    assertEquals("worker-value", workerOnlyAfterRun)
    assertNull(traceIdAfterRun)
  }
}
