package io.github.ankushtripathi.common.exception.mapper

import java.sql.SQLException
import java.util.concurrent.ConcurrentHashMap

import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.EmptyResultDataAccessException
import org.springframework.stereotype.Component

import io.github.ankushtripathi.common.exception.code.ErrorCode
import io.github.ankushtripathi.common.exception.code.StandardErrorCodes
import jakarta.annotation.PostConstruct

/** Looks up the [ErrorCode] registered for an exception's type, walking superclasses. */
@Component
class ExceptionMappingRegistry {
  private val mappings = ConcurrentHashMap<Class<out Throwable>, ErrorCode>()

  @PostConstruct
  fun init() {
    register(DataIntegrityViolationException::class.java, StandardErrorCodes.Database.DbError)
    register(
      EmptyResultDataAccessException::class.java,
      StandardErrorCodes.General.ResourceNotFound,
    )
    register(DataAccessException::class.java, StandardErrorCodes.Database.DbError)
    register(SQLException::class.java, StandardErrorCodes.Database.DbError)
    register(IllegalArgumentException::class.java, StandardErrorCodes.General.BadRequest)
    register(IllegalStateException::class.java, StandardErrorCodes.General.BadRequest)
  }

  fun register(
    exceptionClass: Class<out Throwable>,
    errorCode: ErrorCode,
  ) {
    mappings[exceptionClass] = errorCode
  }

  fun findErrorCode(exception: Throwable): ErrorCode {
    mappings[exception.javaClass]?.let { return it }

    for (entry in mappings.entries) {
      if (entry.key.isInstance(exception)) {
        return entry.value
      }
    }

    return StandardErrorCodes.Unknown.UnknownError
  }

  fun getAllMappings(): Map<Class<out Throwable>, ErrorCode> = mappings.toMap()
}
