package io.github.ankushtripathi.common.exception.mapper

import java.sql.SQLException

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

class SqlExceptionMapperTest {
  private val mapper = SqlExceptionMapper()

  @Test
  fun `integrity constraint violation sqlState maps to CONSTRAINT_VIOLATION`() {
    val ex = SQLException("duplicate key", "23505", 0)

    assertSame(StandardErrorCodes.Database.ConstraintViolation, mapper.mapToErrorCode(ex))
  }

  @Test
  fun `connection error sqlState maps to CONNECTION_ERROR`() {
    val ex = SQLException("connection refused", "08001", 0)

    assertSame(StandardErrorCodes.Database.ConnectionError, mapper.mapToErrorCode(ex))
  }

  @Test
  fun `syntax error sqlState maps to QUERY_ERROR`() {
    val ex = SQLException("syntax error", "42601", 0)

    assertSame(StandardErrorCodes.Database.QueryError, mapper.mapToErrorCode(ex))
  }

  @Test
  fun `data type error sqlState maps to QUERY_ERROR`() {
    val ex = SQLException("numeric value out of range", "22003", 0)

    assertSame(StandardErrorCodes.Database.QueryError, mapper.mapToErrorCode(ex))
  }

  @Test
  fun `unrecognized sqlState falls back to DB_ERROR`() {
    val ex = SQLException("something else", "HY000", 0)

    assertSame(StandardErrorCodes.Database.DbError, mapper.mapToErrorCode(ex))
  }

  @Test
  fun `missing sqlState falls back to DB_ERROR without throwing`() {
    val ex = SQLException("no sql state", null, 0)

    assertSame(StandardErrorCodes.Database.DbError, mapper.mapToErrorCode(ex))
  }

  @Test
  fun `createDbException wraps the SQLException with a descriptive message and details`() {
    val cause = SQLException("duplicate key value", "23505", 999)

    val dbException = mapper.createDbException(cause)

    assertEquals(
      StandardErrorCodes.Database.ConstraintViolation.getCode(),
      dbException.getCode(),
    )
    assertEquals("Database error: duplicate key value", dbException.message)
    assertSame(cause, dbException.cause)
    assertEquals(
      mapOf("sqlState" to "23505", "vendorCode" to 999, "message" to "duplicate key value"),
      dbException.details,
    )
  }

  @Test
  fun `extractDetails returns sqlState, vendorCode and message`() {
    val ex = SQLException("boom", "08006", 7)

    assertEquals(
      mapOf("sqlState" to "08006", "vendorCode" to 7, "message" to "boom"),
      mapper.extractDetails(ex),
    )
  }
}
