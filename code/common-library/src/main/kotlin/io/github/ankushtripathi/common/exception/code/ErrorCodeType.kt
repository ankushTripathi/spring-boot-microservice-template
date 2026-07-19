package io.github.ankushtripathi.common.exception.code

/** The category of failure being represented, packed into the upper bits of an [ErrorCode]. */
enum class ErrorCodeType(val code: Int) {
  VALIDATION(code = 0x00100000),
  RESOURCE(code = 0x00200000),
  PERMISSION(code = 0x00300000),
  SYSTEM(code = 0x00F00000),
}
