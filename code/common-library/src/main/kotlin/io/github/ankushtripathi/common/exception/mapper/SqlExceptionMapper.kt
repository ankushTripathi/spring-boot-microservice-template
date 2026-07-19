package io.github.ankushtripathi.common.exception.mapper

import java.sql.SQLException

import org.springframework.stereotype.Component

import io.github.ankushtripathi.common.exception.DBException
import io.github.ankushtripathi.common.exception.code.ErrorCode
import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

/** Maps a [SQLException]'s SQL state to the corresponding [StandardErrorCodes.Database] code. */
@Component
class SqlExceptionMapper {
  fun mapToErrorCode(ex: SQLException): ErrorCode {
    val sqlState = ex.sqlState ?: ""

    return when (sqlState) {
      in INTEGRITY_CONSTRAINT_VIOLATIONS -> StandardErrorCodes.Database.ConstraintViolation
      in CONNECTION_ERRORS -> StandardErrorCodes.Database.ConnectionError
      in SYNTAX_ERRORS, in DATA_TYPE_ERRORS -> StandardErrorCodes.Database.QueryError
      else -> StandardErrorCodes.Database.DbError
    }
  }

  fun createDbException(ex: SQLException): DBException {
    val errorCode = mapToErrorCode(ex)
    return DBException(
      errorCode,
      "Database error: ${ex.message}",
      ex,
      details = extractDetails(ex),
    )
  }

  fun extractDetails(ex: SQLException): Map<String, Any?> =
    mapOf(
      "sqlState" to ex.sqlState,
      "vendorCode" to ex.errorCode,
      "message" to ex.message,
    )

  /** SQL state code groupings used to classify a [SQLException]. */
  companion object {
    // SQL state codes (5-char strings per SQL standard; PostgreSQL uses these, not vendor errorCode)
    private val INTEGRITY_CONSTRAINT_VIOLATIONS =
      setOf(
        "23000",
        "23001",
        "23502",
        "23503",
        "23505",
        "23514",
      )

    private val CONNECTION_ERRORS =
      setOf(
        "08000",
        "08001",
        "08003",
        "08004",
        "08006",
        "08007",
      )

    private val SYNTAX_ERRORS =
      setOf(
        "42000",
        "42601",
      )

    private val DATA_TYPE_ERRORS =
      setOf(
        "22000",
        "22001",
        "22003",
        "22007",
        "22008",
      )
  }
}
