package io.github.ankushtripathi.common.observability.async

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.slf4j.MDC
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor

private const val AWAIT_TIMEOUT_SECONDS = 5L

class MdcThreadPoolTaskExecutorCustomizerTest {
  @Test
  fun `customize wires the task decorator so submitted tasks see the caller's MDC`() {
    val executor = ThreadPoolTaskExecutor()
    executor.initialize()
    MdcThreadPoolTaskExecutorCustomizer(MdcContextTaskDecorator()).customize(executor)

    MDC.put("traceId", "trace-1")
    var observedTraceId: String? = null
    val latch = CountDownLatch(1)
    executor.execute {
      observedTraceId = MDC.get("traceId")
      latch.countDown()
    }
    latch.await(AWAIT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
    MDC.clear()
    executor.shutdown()

    assertEquals("trace-1", observedTraceId)
  }
}
