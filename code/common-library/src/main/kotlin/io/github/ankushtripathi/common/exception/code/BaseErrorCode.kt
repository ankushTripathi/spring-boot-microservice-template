package io.github.ankushtripathi.common.exception.code

/** Packs an [ErrorCodeSource], an [ErrorCodeType] and a detail code into a single stable code. */
object BaseErrorCode {
  private const val DETAIL_CODE_MASK = 0xFFFF
  private const val SOURCE_MASK = 0x0F000000
  private const val TYPE_MASK = 0x00F00000

  fun createCode(
    source: ErrorCodeSource,
    type: ErrorCodeType,
    detailCode: Int,
  ): Int {
    val sanitizedDetailCode = detailCode and DETAIL_CODE_MASK
    return source.code or type.code or sanitizedDetailCode
  }

  fun createValidationError(detailCode: Int): Int =
    createCode(ErrorCodeSource.APP, ErrorCodeType.VALIDATION, detailCode)

  fun createResourceError(detailCode: Int): Int =
    createCode(ErrorCodeSource.APP, ErrorCodeType.RESOURCE, detailCode)

  fun createDbError(detailCode: Int): Int =
    createCode(ErrorCodeSource.DB, ErrorCodeType.SYSTEM, detailCode)

  fun createSecurityError(detailCode: Int): Int =
    createCode(ErrorCodeSource.SECURITY, ErrorCodeType.PERMISSION, detailCode)

  fun createSystemError(detailCode: Int): Int =
    createCode(ErrorCodeSource.APP, ErrorCodeType.SYSTEM, detailCode)

  fun createUnknownError(): Int =
    createCode(ErrorCodeSource.UNKNOWN, ErrorCodeType.SYSTEM, detailCode = 0xFFFF)

  fun extractSource(code: Int): Int = code and SOURCE_MASK

  fun extractType(code: Int): Int = code and TYPE_MASK

  fun extractDetail(code: Int): Int = code and DETAIL_CODE_MASK
}
