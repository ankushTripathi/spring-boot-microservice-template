package io.github.ankushtripathi.common.exception

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** The request payload failed validation, optionally with per-field error messages. */
class ValidationException(
  errorCode: ErrorCode,
  fieldErrors: Map<String, String> = emptyMap(),
  message: String? = null,
  cause: Throwable? = null,
) : ClientException(
    errorCode,
    message,
    cause,
    details = fieldErrors.takeIf { it.isNotEmpty() },
  )
