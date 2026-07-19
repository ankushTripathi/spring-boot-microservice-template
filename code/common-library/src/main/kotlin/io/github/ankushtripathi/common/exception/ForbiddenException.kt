package io.github.ankushtripathi.common.exception

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** The caller is authenticated but not authorized to perform this operation. */
class ForbiddenException(
  errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
) : ClientException(errorCode, message, cause)
