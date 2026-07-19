package io.github.ankushtripathi.common.exception.code

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class BaseErrorCodeTest {
  @Test
  fun `createCode combines source, type and detail without overlap`() {
    val code = BaseErrorCode.createCode(ErrorCodeSource.DB, ErrorCodeType.VALIDATION, 0x0042)

    assertEquals(ErrorCodeSource.DB.code, BaseErrorCode.extractSource(code))
    assertEquals(ErrorCodeType.VALIDATION.code, BaseErrorCode.extractType(code))
    assertEquals(0x0042, BaseErrorCode.extractDetail(code))
  }

  @Test
  fun `createCode masks detail to 16 bits`() {
    val code = BaseErrorCode.createCode(ErrorCodeSource.APP, ErrorCodeType.SYSTEM, 0x1FFFF)

    assertEquals(0xFFFF, BaseErrorCode.extractDetail(code))
  }

  @Test
  fun `createValidationError uses APP source and VALIDATION type`() {
    val code = BaseErrorCode.createValidationError(0x0007)

    assertEquals(ErrorCodeSource.APP.code, BaseErrorCode.extractSource(code))
    assertEquals(ErrorCodeType.VALIDATION.code, BaseErrorCode.extractType(code))
    assertEquals(0x0007, BaseErrorCode.extractDetail(code))
  }

  @Test
  fun `createResourceError uses APP source and RESOURCE type`() {
    val code = BaseErrorCode.createResourceError(0x0003)

    assertEquals(ErrorCodeSource.APP.code, BaseErrorCode.extractSource(code))
    assertEquals(ErrorCodeType.RESOURCE.code, BaseErrorCode.extractType(code))
    assertEquals(0x0003, BaseErrorCode.extractDetail(code))
  }

  @Test
  fun `createDbError uses DB source and SYSTEM type`() {
    val code = BaseErrorCode.createDbError(0x0001)

    assertEquals(ErrorCodeSource.DB.code, BaseErrorCode.extractSource(code))
    assertEquals(ErrorCodeType.SYSTEM.code, BaseErrorCode.extractType(code))
  }

  @Test
  fun `createSecurityError uses SECURITY source and PERMISSION type`() {
    val code = BaseErrorCode.createSecurityError(0x0002)

    assertEquals(ErrorCodeSource.SECURITY.code, BaseErrorCode.extractSource(code))
    assertEquals(ErrorCodeType.PERMISSION.code, BaseErrorCode.extractType(code))
  }

  @Test
  fun `createSystemError uses APP source and SYSTEM type`() {
    val code = BaseErrorCode.createSystemError(0x0001)

    assertEquals(ErrorCodeSource.APP.code, BaseErrorCode.extractSource(code))
    assertEquals(ErrorCodeType.SYSTEM.code, BaseErrorCode.extractType(code))
  }

  @Test
  fun `createUnknownError uses UNKNOWN source, SYSTEM type and max detail`() {
    val code = BaseErrorCode.createUnknownError()

    assertEquals(ErrorCodeSource.UNKNOWN.code, BaseErrorCode.extractSource(code))
    assertEquals(ErrorCodeType.SYSTEM.code, BaseErrorCode.extractType(code))
    assertEquals(0xFFFF, BaseErrorCode.extractDetail(code))
  }
}
