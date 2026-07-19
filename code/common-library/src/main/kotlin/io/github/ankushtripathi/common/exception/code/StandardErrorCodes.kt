package io.github.ankushtripathi.common.exception.code

/** Canonical [ErrorCode] catalogue for this service, grouped by category. */
object StandardErrorCodes {
  /** General-purpose client and system error codes not tied to a specific subsystem. */
  object General {
    /** The request payload failed validation. */
    object ValidationError : ErrorCode {
      private val code = BaseErrorCode.createValidationError(detailCode = 0x0001)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Validation error"
    }

    /** The request was malformed or missing required data. */
    object BadRequest : ErrorCode {
      private val code = BaseErrorCode.createValidationError(detailCode = 0x0002)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Bad request"
    }

    /** The requested resource does not exist. */
    object ResourceNotFound : ErrorCode {
      private val code = BaseErrorCode.createResourceError(detailCode = 0x0001)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Resource not found"
    }

    /** A resource with the given identity already exists. */
    object ResourceAlreadyExists : ErrorCode {
      private val code = BaseErrorCode.createResourceError(detailCode = 0x0002)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Resource already exists"
    }

    /** The request conflicts with the current state of the resource. */
    object Conflict : ErrorCode {
      private val code = BaseErrorCode.createResourceError(detailCode = 0x0003)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Resource conflict"
    }

    /** An unspecified system-level error occurred. */
    object SystemError : ErrorCode {
      private val code = BaseErrorCode.createSystemError(detailCode = 0x0001)

      override fun getCode(): Int = code

      override fun getMessage(): String = "System error"
    }

    /** The operation did not complete within its time budget. */
    object Timeout : ErrorCode {
      private val code = BaseErrorCode.createSystemError(detailCode = 0x0002)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Operation timed out"
    }

    /** The requested operation is not implemented. */
    object NotImplemented : ErrorCode {
      private val code = BaseErrorCode.createSystemError(detailCode = 0x0003)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Not implemented"
    }
  }

  /** Error codes for database access failures. */
  object Database {
    /** An unspecified database error occurred. */
    object DbError : ErrorCode {
      private val code = BaseErrorCode.createDbError(detailCode = 0x0001)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Database error"
    }

    /** The database connection could not be established or was lost. */
    object ConnectionError : ErrorCode {
      private val code = BaseErrorCode.createDbError(detailCode = 0x0002)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Database connection error"
    }

    /** The query could not be executed. */
    object QueryError : ErrorCode {
      private val code = BaseErrorCode.createDbError(detailCode = 0x0003)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Database query error"
    }

    /** The database transaction failed. */
    object TransactionError : ErrorCode {
      private val code = BaseErrorCode.createDbError(detailCode = 0x0004)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Database transaction error"
    }

    /** A database constraint (e.g. uniqueness, foreign key) was violated. */
    object ConstraintViolation : ErrorCode {
      private val code = BaseErrorCode.createDbError(detailCode = 0x0005)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Database constraint violation"
    }
  }

  /** Error codes for authentication and authorization failures. */
  object Security {
    /** The caller's identity could not be established. */
    object AuthenticationError : ErrorCode {
      private val code = BaseErrorCode.createSecurityError(detailCode = 0x0001)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Authentication error"
    }

    /** The caller is authenticated but not authorized for this operation. */
    object AuthorizationError : ErrorCode {
      private val code = BaseErrorCode.createSecurityError(detailCode = 0x0002)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Authorization error"
    }

    /** Access to the resource was denied. */
    object AccessDenied : ErrorCode {
      private val code = BaseErrorCode.createSecurityError(detailCode = 0x0003)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Access denied"
    }

    /** The provided token is invalid. */
    object InvalidToken : ErrorCode {
      private val code = BaseErrorCode.createSecurityError(detailCode = 0x0004)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Invalid token"
    }

    /** The provided token has expired. */
    object TokenExpired : ErrorCode {
      private val code = BaseErrorCode.createSecurityError(detailCode = 0x0005)

      override fun getCode(): Int = code

      override fun getMessage(): String = "Token expired"
    }
  }

  /** Error codes for failures calling external services. */
  object Integration {
    /** An external API call returned an error. */
    object ApiError : ErrorCode {
      private val code =
        BaseErrorCode.createCode(
          ErrorCodeSource.INTEGRATION,
          ErrorCodeType.SYSTEM,
          detailCode = 0x0001,
        )

      override fun getCode(): Int = code

      override fun getMessage(): String = "External API error"
    }

    /** The connection to an external service could not be established or was lost. */
    object ConnectionError : ErrorCode {
      private val code =
        BaseErrorCode.createCode(
          ErrorCodeSource.INTEGRATION,
          ErrorCodeType.SYSTEM,
          detailCode = 0x0002,
        )

      override fun getCode(): Int = code

      override fun getMessage(): String = "Connection error to external service"
    }

    /** An external service did not respond within its time budget. */
    object Timeout : ErrorCode {
      private val code =
        BaseErrorCode.createCode(
          ErrorCodeSource.INTEGRATION,
          ErrorCodeType.SYSTEM,
          detailCode = 0x0003,
        )

      override fun getCode(): Int = code

      override fun getMessage(): String = "External service timeout"
    }

    /** An external service's response could not be parsed. */
    object ResponseParsingError : ErrorCode {
      private val code =
        BaseErrorCode.createCode(
          ErrorCodeSource.INTEGRATION,
          ErrorCodeType.SYSTEM,
          detailCode = 0x0004,
        )

      override fun getCode(): Int = code

      override fun getMessage(): String = "Error parsing external service response"
    }
  }

  /** Fallback error code for exceptions that don't map to a known category. */
  object Unknown {
    /** No more specific error code applies. */
    object UnknownError : ErrorCode {
      private val code = BaseErrorCode.createUnknownError()

      override fun getCode(): Int = code

      override fun getMessage(): String = "Unknown error"
    }
  }
}
