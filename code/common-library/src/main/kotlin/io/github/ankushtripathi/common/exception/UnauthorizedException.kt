package io.github.ankushtripathi.common.exception

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** The caller's identity could not be established. */
class UnauthorizedException(
  errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
) : ClientException(errorCode, message, cause)
