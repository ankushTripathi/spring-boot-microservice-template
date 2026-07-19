package io.github.ankushtripathi.common.exception

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** Base type for exceptions caused by a failure on our side (maps to 5xx). */
open class ServerException(
  errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
  details: Any? = null,
) : BaseApplicationException(errorCode, message, cause, details)
