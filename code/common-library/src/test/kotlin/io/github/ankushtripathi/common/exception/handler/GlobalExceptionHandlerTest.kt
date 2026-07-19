package io.github.ankushtripathi.common.exception.handler

import java.sql.SQLException

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.core.MethodParameter
import org.springframework.dao.DataAccessException
import org.springframework.dao.EmptyResultDataAccessException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.validation.BeanPropertyBindingResult
import org.springframework.validation.FieldError
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.context.request.ServletWebRequest
import org.springframework.web.context.request.WebRequest

import io.github.ankushtripathi.common.exception.ClientException
import io.github.ankushtripathi.common.exception.ConflictException
import io.github.ankushtripathi.common.exception.DBException
import io.github.ankushtripathi.common.exception.ForbiddenException
import io.github.ankushtripathi.common.exception.ResourceNotFoundException
import io.github.ankushtripathi.common.exception.ServerException
import io.github.ankushtripathi.common.exception.UnauthorizedException
import io.github.ankushtripathi.common.exception.code.StandardErrorCodes
import io.github.ankushtripathi.common.exception.mapper.ExceptionMappingRegistry
import io.github.ankushtripathi.common.exception.mapper.SqlExceptionMapper
import io.github.ankushtripathi.common.exception.model.ErrorResponse
import io.mockk.every
import io.mockk.mockk
import jakarta.validation.ConstraintViolation
import jakarta.validation.ConstraintViolationException
import jakarta.validation.Path

class GlobalExceptionHandlerTest {
  private val sqlExceptionMapper = mockk<SqlExceptionMapper>()
  private val exceptionMappingRegistry = mockk<ExceptionMappingRegistry>()
  private lateinit var handler: GlobalExceptionHandler

  @BeforeEach
  fun setUp() {
    handler = GlobalExceptionHandler(sqlExceptionMapper, exceptionMappingRegistry)
  }

  private fun servletRequest(path: String = "/api/things"): WebRequest =
    ServletWebRequest(MockHttpServletRequest("GET", path))

  // handleMethodArgumentNotValid/handleExceptionInternal are `protected` overrides of
  // ResponseEntityExceptionHandler hooks — invoked reflectively since the test isn't a subclass.
  @Suppress("UNCHECKED_CAST")
  private fun invokeHandleMethodArgumentNotValid(
    ex: MethodArgumentNotValidException,
    headers: HttpHeaders,
    status: HttpStatusCode,
    request: WebRequest,
  ): ResponseEntity<Any> {
    val method =
      GlobalExceptionHandler::class.java.getDeclaredMethod(
        "handleMethodArgumentNotValid",
        MethodArgumentNotValidException::class.java,
        HttpHeaders::class.java,
        HttpStatusCode::class.java,
        WebRequest::class.java,
      )
    method.isAccessible = true
    return method.invoke(handler, ex, headers, status, request) as ResponseEntity<Any>
  }

  @Suppress("UNCHECKED_CAST")
  private fun invokeHandleExceptionInternal(
    ex: Exception,
    body: Any?,
    headers: HttpHeaders,
    statusCode: HttpStatusCode,
    request: WebRequest,
  ): ResponseEntity<Any> {
    val method =
      GlobalExceptionHandler::class.java.getDeclaredMethod(
        "handleExceptionInternal",
        Exception::class.java,
        Any::class.java,
        HttpHeaders::class.java,
        HttpStatusCode::class.java,
        WebRequest::class.java,
      )
    method.isAccessible = true
    return method.invoke(handler, ex, body, headers, statusCode, request) as ResponseEntity<Any>
  }

  // -- handleBaseApplicationException -------------------------------------------------------

  @Test
  fun `ResourceNotFoundException maps to 404`() {
    val response =
      handler.handleBaseApplicationException(
        ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound),
        servletRequest(),
      )

    assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
  }

  @Test
  fun `UnauthorizedException maps to 401`() {
    val response =
      handler.handleBaseApplicationException(
        UnauthorizedException(StandardErrorCodes.Security.AuthenticationError),
        servletRequest(),
      )

    assertEquals(HttpStatus.UNAUTHORIZED, response.statusCode)
  }

  @Test
  fun `ForbiddenException maps to 403`() {
    val response =
      handler.handleBaseApplicationException(
        ForbiddenException(StandardErrorCodes.Security.AccessDenied),
        servletRequest(),
      )

    assertEquals(HttpStatus.FORBIDDEN, response.statusCode)
  }

  @Test
  fun `ConflictException maps to 409`() {
    val response =
      handler.handleBaseApplicationException(
        ConflictException(StandardErrorCodes.General.Conflict),
        servletRequest(),
      )

    assertEquals(HttpStatus.CONFLICT, response.statusCode)
  }

  @Test
  fun `plain ClientException maps to 400`() {
    val response =
      handler.handleBaseApplicationException(
        ClientException(StandardErrorCodes.General.BadRequest),
        servletRequest(),
      )

    assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
  }

  @Test
  fun `plain ServerException maps to 500`() {
    val response =
      handler.handleBaseApplicationException(
        ServerException(StandardErrorCodes.General.SystemError),
        servletRequest(),
      )

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
  }

  @Test
  fun `error response body carries the exception's code, message and request path`() {
    val ex = ClientException(StandardErrorCodes.General.BadRequest, message = "nope")
    val response = handler.handleBaseApplicationException(ex, servletRequest("/api/orders/1"))

    val body = response.body as ErrorResponse
    assertEquals(StandardErrorCodes.General.BadRequest.getCode(), body.errorCode)
    assertEquals(StandardErrorCodes.General.BadRequest.getHexCode(), body.errorCodeHex)
    assertEquals("nope", body.message)
    assertEquals("/api/orders/1", body.path)
  }

  @Test
  fun `path falls back to unknown for a non-servlet WebRequest`() {
    val ex = ClientException(StandardErrorCodes.General.BadRequest)
    val response = handler.handleBaseApplicationException(ex, mockk<WebRequest>())

    assertEquals("unknown", (response.body as ErrorResponse).path)
  }

  // -- handleEmptyResult ----------------------------------------------------------------------

  @Test
  fun `EmptyResultDataAccessException maps to 404 with RESOURCE_NOT_FOUND`() {
    val response =
      handler.handleEmptyResult(
        EmptyResultDataAccessException(1),
        servletRequest(),
      )

    assertEquals(HttpStatus.NOT_FOUND, response.statusCode)
    assertEquals(
      StandardErrorCodes.General.ResourceNotFound.getCode(),
      response.body?.errorCode,
    )
  }

  // -- handleDatabaseException ------------------------------------------------------------------

  @Test
  fun `SQLException is delegated to SqlExceptionMapper`() {
    val sqlEx = SQLException("dup key", "23505", 1)
    val mapped =
      DBException(
        StandardErrorCodes.Database.ConstraintViolation,
        "Database error: dup key",
        sqlEx,
      )
    every { sqlExceptionMapper.createDbException(sqlEx) } returns mapped

    val response = handler.handleDatabaseException(sqlEx, servletRequest())

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
    assertEquals(
      StandardErrorCodes.Database.ConstraintViolation.getCode(),
      response.body?.errorCode,
    )
  }

  @Test
  fun `non-SQLException DataAccessException falls back to generic DB_ERROR`() {
    val dataAccessEx = object : DataAccessException("pool exhausted") {}

    val response = handler.handleDatabaseException(dataAccessEx, servletRequest())

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
    assertEquals(StandardErrorCodes.Database.DbError.getCode(), response.body?.errorCode)
  }

  // -- handleConstraintViolation ----------------------------------------------------------------

  @Test
  fun `constraint violations are collected into field errors`() {
    val path = mockk<Path>()
    every { path.toString() } returns "email"
    val violation = mockk<ConstraintViolation<Any>>()
    every { violation.propertyPath } returns path
    every { violation.message } returns "must be a valid email"

    val ex = ConstraintViolationException(setOf(violation))

    val response = handler.handleConstraintViolation(ex, servletRequest())

    assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    assertEquals(
      StandardErrorCodes.General.ValidationError.getCode(),
      response.body?.errorCode,
    )
    assertEquals(mapOf("email" to "must be a valid email"), response.body?.details)
  }

  // -- handleCommonExceptions -------------------------------------------------------------------

  @Test
  fun `IllegalArgumentException resolves its error code through the registry`() {
    val ex = IllegalArgumentException("bad arg")
    every {
      exceptionMappingRegistry.findErrorCode(ex)
    } returns StandardErrorCodes.General.BadRequest

    val response = handler.handleCommonExceptions(ex, servletRequest())

    assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    assertEquals(StandardErrorCodes.General.BadRequest.getCode(), response.body?.errorCode)
  }

  // -- handleUnexpectedException ----------------------------------------------------------------

  @Test
  fun `an unmapped Exception resolves its error code through the registry`() {
    val ex = RuntimeException("boom")
    every { exceptionMappingRegistry.findErrorCode(ex) } returns StandardErrorCodes.General.Conflict

    val response = handler.handleUnexpectedException(ex, servletRequest())

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
    assertEquals(StandardErrorCodes.General.Conflict.getCode(), response.body?.errorCode)
    assertEquals("An unexpected error occurred", response.body?.message)
  }

  @Test
  fun `a non-Exception Throwable falls back to UNKNOWN_ERROR without consulting the registry`() {
    val error = object : Throwable("fatal") {}

    val response = handler.handleUnexpectedException(error, servletRequest())

    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.statusCode)
    assertEquals(StandardErrorCodes.Unknown.UnknownError.getCode(), response.body?.errorCode)
  }

  // -- handleMethodArgumentNotValid --------------------------------------------------------------

  private data class DummyTarget(val name: String? = null)

  @Suppress("UNUSED_PARAMETER")
  private fun dummyMethod(value: String) = Unit

  @Test
  fun `field errors from bean validation are collected with the object name in the message`() {
    val bindingResult = BeanPropertyBindingResult(DummyTarget(), "dummyTarget")
    bindingResult.addError(FieldError("dummyTarget", "name", "must not be blank"))
    val parameter =
      MethodParameter(this::class.java.getDeclaredMethod("dummyMethod", String::class.java), 0)
    val ex = MethodArgumentNotValidException(parameter, bindingResult)

    val response =
      invokeHandleMethodArgumentNotValid(
        ex,
        HttpHeaders(),
        HttpStatus.BAD_REQUEST,
        servletRequest(),
      )

    assertEquals(HttpStatus.BAD_REQUEST, response.statusCode)
    val body = response.body as ErrorResponse
    assertEquals(StandardErrorCodes.General.ValidationError.getCode(), body.errorCode)
    assertEquals(mapOf("name" to "must not be blank"), body.details)
    assertEquals("Validation failed for object 'dummyTarget'", body.message)
  }

  // -- handleExceptionInternal ------------------------------------------------------------------

  @Test
  fun `handleExceptionInternal resolves the error code and preserves status and headers`() {
    val ex = Exception("method not allowed")
    every {
      exceptionMappingRegistry.findErrorCode(ex)
    } returns StandardErrorCodes.General.BadRequest
    val headers = HttpHeaders().apply { add("Allow", "GET") }

    val response =
      invokeHandleExceptionInternal(
        ex,
        null,
        headers,
        HttpStatus.METHOD_NOT_ALLOWED,
        servletRequest(),
      )

    assertEquals(HttpStatus.METHOD_NOT_ALLOWED, response.statusCode)
    assertEquals(listOf("GET"), response.headers["Allow"])
    val body = response.body as ErrorResponse
    assertEquals(StandardErrorCodes.General.BadRequest.getCode(), body.errorCode)
    assertEquals("method not allowed", body.message)
  }

  @Test
  fun `handleExceptionInternal falls back to status text when exception has no message`() {
    val ex = object : Exception() {}
    every {
      exceptionMappingRegistry.findErrorCode(ex)
    } returns StandardErrorCodes.Unknown.UnknownError

    val response =
      invokeHandleExceptionInternal(
        ex,
        null,
        HttpHeaders(),
        HttpStatus.INTERNAL_SERVER_ERROR,
        servletRequest(),
      )

    val body = response.body as ErrorResponse
    assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.toString(), body.message)
    assertNull(ex.message)
  }
}
