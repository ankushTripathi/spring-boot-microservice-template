package io.github.ankushtripathi.common.exception

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** The request conflicts with the current state of the target resource. */
class ConflictException(
  errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
  details: Any? = null,
) : ClientException(errorCode, message, cause, details)
