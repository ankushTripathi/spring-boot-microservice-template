package io.github.ankushtripathi.common.exception.config

import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.context.annotation.Import

import io.github.ankushtripathi.common.exception.handler.GlobalExceptionHandler
import io.github.ankushtripathi.common.exception.mapper.ExceptionMappingRegistry
import io.github.ankushtripathi.common.exception.mapper.SqlExceptionMapper

/**
 * Registers the exception-handling beans shipped by common-library. These are plain
 * `@Component`/`@ControllerAdvice` classes, but a consuming application's component scan (rooted
 * at its own base package) never reaches `io.github.ankushtripathi.common`, so without this
 * `@Import` they are never picked up and [GlobalExceptionHandler] never runs.
 */
@AutoConfiguration
@Import(SqlExceptionMapper::class, ExceptionMappingRegistry::class, GlobalExceptionHandler::class)
class ExceptionHandlingAutoConfiguration
