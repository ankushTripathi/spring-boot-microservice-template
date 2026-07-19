package io.github.ankushtripathi.setup.microservice.service

import java.util.UUID

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

import io.github.ankushtripathi.common.exception.ConflictException
import io.github.ankushtripathi.common.exception.ResourceNotFoundException
import io.github.ankushtripathi.common.exception.code.StandardErrorCodes
import io.github.ankushtripathi.setup.microservice.domain.Widget
import io.github.ankushtripathi.setup.microservice.entity.WidgetEntity
import io.github.ankushtripathi.setup.microservice.mapper.WidgetMapper
import io.github.ankushtripathi.setup.microservice.repository.WidgetRepository

@Service
class WidgetService(
  private val repository: WidgetRepository,
  private val mapper: WidgetMapper,
) {
  @Transactional
  fun create(widget: Widget): WidgetEntity {
    ensureNameAvailable(widget.name)
    return repository.save(mapper.toEntity(widget))
  }

  fun get(id: UUID): WidgetEntity = findOrThrow(id)

  fun list(pageable: Pageable): Page<WidgetEntity> = repository.findAll(pageable)

  @Transactional
  fun update(
    id: UUID,
    widget: Widget,
  ): WidgetEntity {
    val entity = findOrThrow(id)
    // Only re-check on an actual rename - otherwise updating a widget's own quantity would
    // find its own unchanged name and reject itself as a "duplicate".
    if (!entity.name.equals(widget.name)) {
      ensureNameAvailable(widget.name)
    }
    entity.name = widget.name
    entity.quantity = widget.quantity
    return repository.save(entity)
  }

  @Transactional
  fun delete(id: UUID) {
    repository.delete(findOrThrow(id))
  }

  // Shared by create/update so renaming to a name that collides with a different widget is
  // reported as a 409 the same way a duplicate create is, instead of falling through to a raw
  // DB unique-constraint violation at commit time.
  private fun ensureNameAvailable(name: String) {
    if (repository.existsByName(name)) {
      throw ConflictException(
        StandardErrorCodes.General.Conflict,
        "Widget with name '$name' already exists",
      )
    }
  }

  private fun findOrThrow(id: UUID): WidgetEntity =
    repository.findById(id).orElseThrow {
      ResourceNotFoundException(StandardErrorCodes.General.ResourceNotFound, "Widget", id)
    }
}
