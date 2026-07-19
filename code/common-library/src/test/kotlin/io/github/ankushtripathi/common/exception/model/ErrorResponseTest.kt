package io.github.ankushtripathi.common.exception.model

import java.time.Instant

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class ErrorResponseTest {
  @Test
  fun `fields are stored as given`() {
    val timestamp = Instant.parse("2026-01-01T00:00:00Z")
    val response =
      ErrorResponse(
        errorCode = 42,
        errorCodeHex = "0x2A",
        message = "boom",
        path = "/api/things",
        timestamp = timestamp,
        details = mapOf("k" to "v"),
      )

    assertEquals(42, response.errorCode)
    assertEquals("0x2A", response.errorCodeHex)
    assertEquals("boom", response.message)
    assertEquals("/api/things", response.path)
    assertEquals(timestamp, response.timestamp)
    assertEquals(mapOf("k" to "v"), response.details)
  }

  @Test
  fun `timestamp defaults to now when not provided`() {
    val response =
      ErrorResponse(errorCode = 1, errorCodeHex = "0x1", message = "m", path = "/p")

    assertNotNull(response.timestamp)
  }
}
