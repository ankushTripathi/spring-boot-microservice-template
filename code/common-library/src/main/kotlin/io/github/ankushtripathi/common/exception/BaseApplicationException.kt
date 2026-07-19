package io.github.ankushtripathi.common.exception

import java.time.Instant

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** Base type for all application-thrown exceptions that carry an [ErrorCode]. */
abstract class BaseApplicationException(
  val errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
  val details: Any? = null,
) : RuntimeException(message ?: errorCode.getMessage(), cause) {
  val timestamp: Instant = Instant.now()

  fun getCode(): Int = errorCode.getCode()

  fun getHexCode(): String = errorCode.getHexCode()
}
