package io.github.ankushtripathi.common.exception.code

/** A stable, packed application error code paired with a human-readable message. */
interface ErrorCode {
  fun getCode(): Int

  fun getMessage(): String

  fun getHexCode(): String = "0x${getCode().toString(radix = 16).uppercase()}"
}
