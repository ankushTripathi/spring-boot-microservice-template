package io.github.ankushtripathi.common.exception

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

class ResourceNotFoundExceptionTest {
  @Test
  fun `details are null when neither resourceType nor resourceId are given`() {
    val ex = ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound)

    assertNull(ex.details)
  }

  @Test
  fun `details include only resourceType when resourceId is absent`() {
    val ex =
      ResourceNotFoundException(
        StandardErrorCodes.General.ResourceNotFound,
        resourceType = "User",
      )

    assertEquals(mapOf("resourceType" to "User"), ex.details)
  }

  @Test
  fun `details include both resourceType and resourceId when both are given`() {
    val ex =
      ResourceNotFoundException(
        StandardErrorCodes.General.ResourceNotFound,
        resourceType = "User",
        resourceId = 42,
      )

    assertEquals(mapOf("resourceType" to "User", "resourceId" to 42), ex.details)
  }

  @Test
  fun `secondary constructor generates a default message from resourceType and resourceId`() {
    val ex =
      ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound, "User", 42)

    assertEquals("Resource of type User with ID 42 not found", ex.message)
    assertEquals("User", ex.resourceType)
    assertEquals(42, ex.resourceId)
  }

  @Test
  fun `secondary constructor respects an explicit message`() {
    val ex =
      ResourceNotFoundException(
        StandardErrorCodes.General.ResourceNotFound,
        "User",
        42,
        message = "custom not found message",
      )

    assertEquals("custom not found message", ex.message)
  }
}
