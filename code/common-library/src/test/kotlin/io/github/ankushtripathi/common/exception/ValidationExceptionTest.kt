package io.github.ankushtripathi.common.exception

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

class ValidationExceptionTest {
  @Test
  fun `is a ClientException`() {
    val ex = ValidationException(StandardErrorCodes.General.ValidationError)

    assertTrue(ex is ClientException)
  }

  @Test
  fun `details are null when fieldErrors is empty`() {
    val ex =
      ValidationException(StandardErrorCodes.General.ValidationError, fieldErrors = emptyMap())

    assertNull(ex.details)
  }

  @Test
  fun `details expose fieldErrors when present`() {
    val fieldErrors = mapOf("name" to "must not be blank", "age" to "must be positive")
    val ex =
      ValidationException(
        StandardErrorCodes.General.ValidationError,
        fieldErrors = fieldErrors,
      )

    assertEquals(fieldErrors, ex.details)
  }
}
