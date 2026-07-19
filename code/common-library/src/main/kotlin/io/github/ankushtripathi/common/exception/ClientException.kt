package io.github.ankushtripathi.common.exception

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** Base type for exceptions caused by an invalid request from the caller (maps to 4xx). */
open class ClientException(
  errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
  details: Any? = null,
) : BaseApplicationException(errorCode, message, cause, details)
