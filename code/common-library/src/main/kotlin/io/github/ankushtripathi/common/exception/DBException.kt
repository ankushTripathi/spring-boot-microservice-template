package io.github.ankushtripathi.common.exception

import java.sql.SQLException

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** A database operation failed, optionally carrying the originating [SQLException]'s details. */
class DBException(
  errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
  details: Any? = null,
) : ServerException(errorCode, message, cause, details) {
  val sqlErrorCode: Int? = (cause as? SQLException)?.errorCode
  val sqlState: String? = (cause as? SQLException)?.sqlState
}
