package io.github.ankushtripathi.common.exception.model

import java.time.Instant

/** The JSON body returned for a failed request. */
data class ErrorResponse(
  val errorCode: Int,
  val errorCodeHex: String,
  val message: String,
  val path: String,
  val timestamp: Instant = Instant.now(),
  val details: Any? = null,
)
