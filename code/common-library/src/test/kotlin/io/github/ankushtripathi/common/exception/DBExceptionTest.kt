package io.github.ankushtripathi.common.exception

import java.sql.SQLException

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

class DBExceptionTest {
  @Test
  fun `is a ServerException`() {
    val ex = DBException(StandardErrorCodes.Database.DbError)

    assertTrue(ex is ServerException)
  }

  @Test
  fun `sqlErrorCode and sqlState are extracted when the cause is a SQLException`() {
    val cause = SQLException("constraint violated", "23505", 12345)
    val ex = DBException(StandardErrorCodes.Database.ConstraintViolation, cause = cause)

    assertEquals(12345, ex.sqlErrorCode)
    assertEquals("23505", ex.sqlState)
  }

  @Test
  fun `sqlErrorCode and sqlState are null when there is no cause`() {
    val ex = DBException(StandardErrorCodes.Database.DbError)

    assertNull(ex.sqlErrorCode)
    assertNull(ex.sqlState)
  }

  @Test
  fun `sqlErrorCode and sqlState are null when the cause is not a SQLException`() {
    val ex =
      DBException(
        StandardErrorCodes.Database.DbError,
        cause = IllegalStateException("not sql"),
      )

    assertNull(ex.sqlErrorCode)
    assertNull(ex.sqlState)
  }

  @Test
  fun `details are forwarded to the base exception`() {
    val details = mapOf("sqlState" to "23505", "vendorCode" to 12345)
    val ex = DBException(StandardErrorCodes.Database.ConstraintViolation, details = details)

    assertEquals(details, ex.details)
  }
}
