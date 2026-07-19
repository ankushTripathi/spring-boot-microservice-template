package io.github.ankushtripathi.common.exception

import java.time.Instant

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

class BaseApplicationExceptionTest {
  @Test
  fun `message defaults to the error code's message when none is given`() {
    val ex = ClientException(StandardErrorCodes.General.BadRequest)

    assertEquals(StandardErrorCodes.General.BadRequest.getMessage(), ex.message)
  }

  @Test
  fun `explicit message overrides the error code's default message`() {
    val ex = ClientException(StandardErrorCodes.General.BadRequest, message = "custom message")

    assertEquals("custom message", ex.message)
  }

  @Test
  fun `cause is propagated`() {
    val cause = IllegalStateException("root cause")
    val ex = ClientException(StandardErrorCodes.General.BadRequest, cause = cause)

    assertSame(cause, ex.cause)
  }

  @Test
  fun `details default to null when not provided`() {
    val ex = ClientException(StandardErrorCodes.General.BadRequest)

    assertNull(ex.details)
  }

  @Test
  fun `details are stored when provided`() {
    val details = mapOf("field" to "value")
    val ex = ClientException(StandardErrorCodes.General.BadRequest, details = details)

    assertEquals(details, ex.details)
  }

  @Test
  fun `timestamp is set to roughly now`() {
    val before = Instant.now()
    val ex = ClientException(StandardErrorCodes.General.BadRequest)
    val after = Instant.now()

    assertNotNull(ex.timestamp)
    assertTrue(!ex.timestamp.isBefore(before) && !ex.timestamp.isAfter(after))
  }

  @Test
  fun `getCode and getHexCode delegate to the error code`() {
    val ex = ClientException(StandardErrorCodes.Security.InvalidToken)

    assertEquals(StandardErrorCodes.Security.InvalidToken.getCode(), ex.getCode())
    assertEquals(StandardErrorCodes.Security.InvalidToken.getHexCode(), ex.getHexCode())
  }
}
