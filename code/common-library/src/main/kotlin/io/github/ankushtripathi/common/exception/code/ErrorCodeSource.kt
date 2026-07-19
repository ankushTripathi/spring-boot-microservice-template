package io.github.ankushtripathi.common.exception.code

/** The originating subsystem of a failure, packed into the top bits of an [ErrorCode]. */
enum class ErrorCodeSource(val code: Int) {
  APP(code = 0x01000000),
  DB(code = 0x02000000),
  SECURITY(code = 0x03000000),
  INTEGRATION(code = 0x04000000),
  UNKNOWN(code = 0x0F000000),
}
