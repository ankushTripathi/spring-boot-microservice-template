package io.github.ankushtripathi.common.exception.mapper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.EmptyResultDataAccessException

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes

class ExceptionMappingRegistryTest {
  private val registry = ExceptionMappingRegistry()

  @BeforeEach
  fun setUp() {
    registry.init()
  }

  @Test
  fun `default mappings are registered for known Spring data access exceptions`() {
    assertSame(
      StandardErrorCodes.Database.DbError,
      registry.findErrorCode(DataIntegrityViolationException("bad data")),
    )
    assertSame(
      StandardErrorCodes.General.ResourceNotFound,
      registry.findErrorCode(EmptyResultDataAccessException(1)),
    )
    assertSame(
      StandardErrorCodes.General.BadRequest,
      registry.findErrorCode(IllegalArgumentException("bad arg")),
    )
    assertSame(
      StandardErrorCodes.General.BadRequest,
      registry.findErrorCode(IllegalStateException("bad state")),
    )
  }

  @Test
  fun `an exact class match takes precedence over a broader superclass match`() {
    // Give DataIntegrityViolationException a distinct mapping from its supertype DataAccessException,
    // then confirm the exact-class lookup wins instead of falling through to the isInstance scan.
    registry.register(
      DataIntegrityViolationException::class.java,
      StandardErrorCodes.Database.ConstraintViolation,
    )
    registry.register(DataAccessException::class.java, StandardErrorCodes.Database.DbError)

    assertSame(
      StandardErrorCodes.Database.ConstraintViolation,
      registry.findErrorCode(DataIntegrityViolationException("dup key")),
    )
  }

  @Test
  fun `an unregistered subtype falls back to matching a registered superclass`() {
    class CustomDataAccessException(message: String) : DataAccessException(message)

    assertSame(
      StandardErrorCodes.Database.DbError,
      registry.findErrorCode(CustomDataAccessException("custom")),
    )
  }

  @Test
  fun `an exception with no matching mapping falls back to UNKNOWN_ERROR`() {
    assertSame(
      StandardErrorCodes.Unknown.UnknownError,
      registry.findErrorCode(RuntimeException("totally unrelated")),
    )
  }

  @Test
  fun `register adds and overwrites mappings`() {
    registry.register(RuntimeException::class.java, StandardErrorCodes.General.Conflict)

    assertSame(
      StandardErrorCodes.General.Conflict,
      registry.findErrorCode(RuntimeException("x")),
    )

    registry.register(RuntimeException::class.java, StandardErrorCodes.General.Timeout)

    assertSame(
      StandardErrorCodes.General.Timeout,
      registry.findErrorCode(RuntimeException("x")),
    )
  }

  @Test
  fun `getAllMappings returns an independent snapshot`() {
    val snapshot = registry.getAllMappings()
    registry.register(RuntimeException::class.java, StandardErrorCodes.General.Conflict)

    assertEquals(false, snapshot.containsKey(RuntimeException::class.java))
  }
}
