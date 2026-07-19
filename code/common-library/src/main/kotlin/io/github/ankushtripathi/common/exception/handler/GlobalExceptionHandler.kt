package io.github.ankushtripathi.common.exception.handler

import java.sql.SQLException

import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.dao.EmptyResultDataAccessException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.context.request.ServletWebRequest
import org.springframework.web.context.request.WebRequest
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler

import io.github.ankushtripathi.common.exception.BaseApplicationException
import io.github.ankushtripathi.common.exception.ClientException
import io.github.ankushtripathi.common.exception.ConflictException
import io.github.ankushtripathi.common.exception.DBException
import io.github.ankushtripathi.common.exception.ForbiddenException
import io.github.ankushtripathi.common.exception.ResourceNotFoundException
import io.github.ankushtripathi.common.exception.ServerException
import io.github.ankushtripathi.common.exception.UnauthorizedException
import io.github.ankushtripathi.common.exception.ValidationException
import io.github.ankushtripathi.common.exception.code.StandardErrorCodes
import io.github.ankushtripathi.common.exception.mapper.ExceptionMappingRegistry
import io.github.ankushtripathi.common.exception.mapper.SqlExceptionMapper
import io.github.ankushtripathi.common.exception.model.ErrorResponse
import jakarta.validation.ConstraintViolationException

/** Translates thrown exceptions into a consistent [ErrorResponse] across all controllers. */
@ControllerAdvice
class GlobalExceptionHandler(
  private val sqlExceptionMapper: SqlExceptionMapper,
  private val exceptionMappingRegistry: ExceptionMappingRegistry,
) : ResponseEntityExceptionHandler() {
  private val log = LoggerFactory.getLogger(GlobalExceptionHandler::class.java)

  @ExceptionHandler(BaseApplicationException::class)
  fun handleBaseApplicationException(
    ex: BaseApplicationException,
    request: WebRequest,
  ): ResponseEntity<ErrorResponse> {
    // Most-specific subclasses of ClientException must come before the ClientException fallback
    val status =
      when (ex) {
        is ResourceNotFoundException -> HttpStatus.NOT_FOUND
        is UnauthorizedException -> HttpStatus.UNAUTHORIZED
        is ForbiddenException -> HttpStatus.FORBIDDEN
        is ConflictException -> HttpStatus.CONFLICT
        is ClientException -> HttpStatus.BAD_REQUEST
        is ServerException -> HttpStatus.INTERNAL_SERVER_ERROR
        else -> HttpStatus.INTERNAL_SERVER_ERROR
      }

    if (status.is5xxServerError) {
      log.error("Application exception: ${ex.message}", ex)
    } else {
      log.warn("Application exception: ${ex.message}", ex)
    }

    return ResponseEntity(buildErrorResponse(ex, request), status)
  }

  // EmptyResultDataAccessException is a DataAccessException subclass — handle first so it maps to 404
  @ExceptionHandler(EmptyResultDataAccessException::class)
  fun handleEmptyResult(
    ex: EmptyResultDataAccessException,
    request: WebRequest,
  ): ResponseEntity<ErrorResponse> {
    log.warn("Empty result: ${ex.message}", ex)
    val notFound =
      ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound, ex.message, ex)
    return ResponseEntity(buildErrorResponse(notFound, request), HttpStatus.NOT_FOUND)
  }

  @ExceptionHandler(SQLException::class, DataAccessException::class)
  fun handleDatabaseException(
    ex: Exception,
    request: WebRequest,
  ): ResponseEntity<ErrorResponse> {
    log.error("Database exception: ${ex.message}", ex)
    val dbException =
      when (ex) {
        is SQLException -> sqlExceptionMapper.createDbException(ex)
        else -> DBException(StandardErrorCodes.Database.DbError, ex.message, ex)
      }
    return ResponseEntity(
      buildErrorResponse(dbException, request),
      HttpStatus.INTERNAL_SERVER_ERROR,
    )
  }

  @ExceptionHandler(ConstraintViolationException::class)
  fun handleConstraintViolation(
    ex: ConstraintViolationException,
    request: WebRequest,
  ): ResponseEntity<ErrorResponse> {
    log.warn("Constraint violation: ${ex.message}", ex)

    val fieldErrors =
      ex.constraintViolations.associate {
        it.propertyPath.toString() to it.message
      }
    val validationException =
      ValidationException(
        StandardErrorCodes.General.ValidationError,
        fieldErrors,
        "Validation failed: ${ex.message}",
      )
    return ResponseEntity(
      buildErrorResponse(validationException, request),
      HttpStatus.BAD_REQUEST,
    )
  }

  @ExceptionHandler(IllegalArgumentException::class, IllegalStateException::class)
  fun handleCommonExceptions(
    ex: Exception,
    request: WebRequest,
  ): ResponseEntity<ErrorResponse> {
    log.warn("Common exception: ${ex.message}", ex)
    val clientException =
      ClientException(exceptionMappingRegistry.findErrorCode(ex), ex.message, ex)
    return ResponseEntity(buildErrorResponse(clientException, request), HttpStatus.BAD_REQUEST)
  }

  @ExceptionHandler(Throwable::class)
  fun handleUnexpectedException(
    ex: Throwable,
    request: WebRequest,
  ): ResponseEntity<ErrorResponse> {
    log.error("Unexpected exception: ${ex.message}", ex)
    val errorCode =
      (ex as? Exception)?.let { exceptionMappingRegistry.findErrorCode(it) }
        ?: StandardErrorCodes.Unknown.UnknownError
    val serverException =
      ServerException(
        errorCode,
        "An unexpected error occurred",
        ex,
      )
    return ResponseEntity(
      buildErrorResponse(serverException, request),
      HttpStatus.INTERNAL_SERVER_ERROR,
    )
  }

  override fun handleMethodArgumentNotValid(
    ex: MethodArgumentNotValidException,
    headers: HttpHeaders,
    status: HttpStatusCode,
    request: WebRequest,
  ): ResponseEntity<Any> {
    log.warn("Method argument validation failed: ${ex.message}", ex)

    val fieldErrors =
      ex.bindingResult.fieldErrors.associate {
        it.field to (it.defaultMessage ?: "Invalid value")
      }
    val validationException =
      ValidationException(
        StandardErrorCodes.General.ValidationError,
        fieldErrors,
        "Validation failed for object '${ex.bindingResult.objectName}'",
      )
    return ResponseEntity(
      buildErrorResponse(validationException, request),
      headers,
      HttpStatus.BAD_REQUEST,
    )
  }

  // ResponseEntityExceptionHandler funnels its own built-in handling (unsupported method,
  // unreadable body, no handler found, etc.) through here — override so those also produce
  // our ErrorResponse format instead of the framework's default body.
  override fun handleExceptionInternal(
    ex: Exception,
    body: Any?,
    headers: HttpHeaders,
    statusCode: HttpStatusCode,
    request: WebRequest,
  ): ResponseEntity<Any> {
    if (statusCode.is5xxServerError) {
      log.error("Framework exception: ${ex.message}", ex)
    } else {
      log.warn("Framework exception: ${ex.message}", ex)
    }

    val errorCode = exceptionMappingRegistry.findErrorCode(ex)
    val path = if (request is ServletWebRequest) request.request.requestURI else "unknown"
    val errorResponse =
      ErrorResponse(
        errorCode = errorCode.getCode(),
        errorCodeHex = errorCode.getHexCode(),
        message = ex.message ?: statusCode.toString(),
        path = path,
      )
    return ResponseEntity(errorResponse, headers, statusCode)
  }

  private fun buildErrorResponse(
    ex: BaseApplicationException,
    request: WebRequest,
  ): ErrorResponse {
    val path = if (request is ServletWebRequest) request.request.requestURI else "unknown"
    return ErrorResponse(
      errorCode = ex.getCode(),
      errorCodeHex = ex.getHexCode(),
      message = ex.message ?: "Unknown error",
      path = path,
      timestamp = ex.timestamp,
      details = ex.details,
    )
  }
}
