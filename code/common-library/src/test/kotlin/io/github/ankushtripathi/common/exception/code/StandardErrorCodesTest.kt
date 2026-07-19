package io.github.ankushtripathi.common.exception.code

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StandardErrorCodesTest {
  @Test
  fun `General codes are built from APP source with the expected type`() {
    assertEquals(
      BaseErrorCode.createCode(ErrorCodeSource.APP, ErrorCodeType.VALIDATION, 0x0001),
      StandardErrorCodes.General.ValidationError.getCode(),
    )
    assertEquals(
      BaseErrorCode.createCode(ErrorCodeSource.APP, ErrorCodeType.RESOURCE, 0x0001),
      StandardErrorCodes.General.ResourceNotFound.getCode(),
    )
    assertEquals(
      BaseErrorCode.createCode(ErrorCodeSource.APP, ErrorCodeType.SYSTEM, 0x0001),
      StandardErrorCodes.General.SystemError.getCode(),
    )
  }

  @Test
  fun `Database codes use DB source and SYSTEM type`() {
    assertEquals(
      BaseErrorCode.createCode(ErrorCodeSource.DB, ErrorCodeType.SYSTEM, 0x0005),
      StandardErrorCodes.Database.ConstraintViolation.getCode(),
    )
    assertEquals(
      ErrorCodeSource.DB.code,
      BaseErrorCode.extractSource(StandardErrorCodes.Database.DbError.getCode()),
    )
  }

  @Test
  fun `Security codes use SECURITY source and PERMISSION type`() {
    assertEquals(
      BaseErrorCode.createCode(ErrorCodeSource.SECURITY, ErrorCodeType.PERMISSION, 0x0001),
      StandardErrorCodes.Security.AuthenticationError.getCode(),
    )
  }

  @Test
  fun `Integration codes use INTEGRATION source and SYSTEM type`() {
    assertEquals(
      BaseErrorCode.createCode(ErrorCodeSource.INTEGRATION, ErrorCodeType.SYSTEM, 0x0001),
      StandardErrorCodes.Integration.ApiError.getCode(),
    )
  }

  @Test
  fun `Unknown error uses UNKNOWN source`() {
    assertEquals(
      ErrorCodeSource.UNKNOWN.code,
      BaseErrorCode.extractSource(StandardErrorCodes.Unknown.UnknownError.getCode()),
    )
  }

  @Test
  fun `every standard error code is unique`() {
    val allCodes =
      listOf(
        StandardErrorCodes.General.ValidationError,
        StandardErrorCodes.General.BadRequest,
        StandardErrorCodes.General.ResourceNotFound,
        StandardErrorCodes.General.ResourceAlreadyExists,
        StandardErrorCodes.General.Conflict,
        StandardErrorCodes.General.SystemError,
        StandardErrorCodes.General.Timeout,
        StandardErrorCodes.General.NotImplemented,
        StandardErrorCodes.Database.DbError,
        StandardErrorCodes.Database.ConnectionError,
        StandardErrorCodes.Database.QueryError,
        StandardErrorCodes.Database.TransactionError,
        StandardErrorCodes.Database.ConstraintViolation,
        StandardErrorCodes.Security.AuthenticationError,
        StandardErrorCodes.Security.AuthorizationError,
        StandardErrorCodes.Security.AccessDenied,
        StandardErrorCodes.Security.InvalidToken,
        StandardErrorCodes.Security.TokenExpired,
        StandardErrorCodes.Integration.ApiError,
        StandardErrorCodes.Integration.ConnectionError,
        StandardErrorCodes.Integration.Timeout,
        StandardErrorCodes.Integration.ResponseParsingError,
        StandardErrorCodes.Unknown.UnknownError,
      ).map { it.getCode() }

    assertEquals(
      allCodes.size,
      allCodes.toSet().size,
      "duplicate error code detected among StandardErrorCodes",
    )
    assertTrue(allCodes.isNotEmpty())
  }
}
