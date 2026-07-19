package io.github.ankushtripathi.setup.microservice.controller

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetRequest
import io.github.ankushtripathi.setup.microservice.mapper.WidgetMapper
import io.github.ankushtripathi.setup.microservice.repository.WidgetRepository

/**
 * Test-only endpoint (not part of the Widget quartet): inserts directly via [WidgetRepository],
 * bypassing `WidgetService`'s app-level `existsByName` duplicate check entirely. A real HTTP
 * client (`WidgetController`) can never race its way past that check reliably - on a local
 * Postgres, one create's full existsByName-check-then-commit sequence completes faster than a
 * second HTTP request can even start its own check, so a genuine two-thread race resolves to the
 * intended 409 almost every time, not the raw DB error. This endpoint exists solely to
 * deterministically force the *other* outcome - a real `DataIntegrityViolationException` from
 * Postgres's unique index - so `GlobalExceptionHandler`'s `DataAccessException` branch can be
 * exercised end to end without depending on timing.
 */
@RestController
class WidgetUncheckedCreateTestController(
  private val repository: WidgetRepository,
  private val mapper: WidgetMapper,
) {
  @PostMapping("/_test/widgets/unchecked")
  @Transactional
  fun createWithoutDuplicateCheck(
    @RequestBody request: WidgetRequest,
  ): ResponseEntity<Void> {
    repository.save(mapper.toEntity(mapper.toDomain(request)))
    return ResponseEntity.status(HttpStatus.CREATED).build()
  }
}
