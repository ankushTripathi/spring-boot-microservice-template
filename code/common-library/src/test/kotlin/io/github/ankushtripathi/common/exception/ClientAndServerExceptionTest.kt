package io.github.ankushtripathi.common.exception

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

class ClientAndServerExceptionTest {
  @Test
  fun `ClientException is a BaseApplicationException`() {
    assertTrue(
      ClientException(StandardErrorCodes.General.BadRequest) is BaseApplicationException,
    )
  }

  @Test
  fun `ServerException is a BaseApplicationException`() {
    assertTrue(
      ServerException(StandardErrorCodes.General.SystemError) is BaseApplicationException,
    )
  }

  @Test
  fun `ConflictException is a ClientException`() {
    assertTrue(ConflictException(StandardErrorCodes.General.Conflict) is ClientException)
  }

  @Test
  fun `UnauthorizedException is a ClientException`() {
    assertTrue(
      UnauthorizedException(StandardErrorCodes.Security.AuthenticationError) is ClientException,
    )
  }

  @Test
  fun `ForbiddenException is a ClientException`() {
    assertTrue(ForbiddenException(StandardErrorCodes.Security.AccessDenied) is ClientException)
  }
}
