package io.github.ankushtripathi.common.exception

import io.github.ankushtripathi.common.exception.code.ErrorCode

/** The requested resource does not exist. */
class ResourceNotFoundException(
  errorCode: ErrorCode,
  message: String? = null,
  cause: Throwable? = null,
  val resourceType: String? = null,
  val resourceId: Any? = null,
) : ClientException(
    errorCode,
    message,
    cause,
    details = buildDetails(resourceType, resourceId),
  ) {
  constructor(
    errorCode: ErrorCode,
    resourceType: String,
    resourceId: Any,
    message: String? = null,
    cause: Throwable? = null,
  ) : this(
    errorCode,
    message ?: "Resource of type $resourceType with ID $resourceId not found",
    cause,
    resourceType,
    resourceId,
  )

  /** Helpers for building this exception's structured details payload. */
  companion object {
    private fun buildDetails(
      resourceType: String?,
      resourceId: Any?,
    ): Map<String, Any?>? {
      if (resourceType == null && resourceId == null) return null
      return buildMap {
        resourceType?.let { put("resourceType", it) }
        resourceId?.let { put("resourceId", it) }
      }
    }
  }
}
