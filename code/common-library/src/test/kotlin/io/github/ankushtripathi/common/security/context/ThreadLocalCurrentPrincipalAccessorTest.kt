package io.github.ankushtripathi.common.security.context

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.common.security.CurrentPrincipal

class ThreadLocalCurrentPrincipalAccessorTest {
  private val accessor = ThreadLocalCurrentPrincipalAccessor()

  @Test
  fun `returns null before anything is set`() {
    assertNull(accessor.current())
  }

  @Test
  fun `returns the principal after set`() {
    val principal = CurrentPrincipal(subject = "alice", rawToken = "token")

    accessor.set(principal)

    assertEquals(principal, accessor.current())
  }

  @Test
  fun `returns null after clear`() {
    accessor.set(CurrentPrincipal(subject = "alice", rawToken = "token"))

    accessor.clear()

    assertNull(accessor.current())
  }

  @Test
  fun `is isolated per thread`() {
    accessor.set(CurrentPrincipal(subject = "alice", rawToken = "token"))

    val executor = Executors.newSingleThreadExecutor()
    val otherThreadValue = executor.submit<CurrentPrincipal?> { accessor.current() }.get()
    executor.shutdown()
    executor.awaitTermination(5, TimeUnit.SECONDS)

    assertNull(otherThreadValue)
    assertEquals("alice", accessor.current()?.subject)
  }
}
