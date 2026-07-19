package io.github.ankushtripathi.setup.microservice.mapper

import org.springframework.stereotype.Component

import io.github.ankushtripathi.common.contract.ResourceMapper
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetRequest
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetResponse
import io.github.ankushtripathi.setup.microservice.domain.Widget
import io.github.ankushtripathi.setup.microservice.entity.WidgetEntity

@Component
class WidgetMapper : ResourceMapper<Widget, WidgetEntity, WidgetRequest, WidgetResponse>() {
  override fun toEntity(domain: Widget): WidgetEntity =
    WidgetEntity(name = domain.name, quantity = domain.quantity).apply { id = domain.id }

  override fun toDomain(entity: WidgetEntity): Widget =
    Widget(id = entity.id, name = entity.name, quantity = entity.quantity)

  override fun toDomain(request: WidgetRequest): Widget =
    Widget(id = request.id, name = request.name, quantity = request.quantity)

  override fun toResponse(entity: WidgetEntity): WidgetResponse =
    WidgetResponse(
      id = requireNotNull(entity.id) { "WidgetEntity.id is null - was it persisted?" },
      createdAt =
        requireNotNull(entity.createdAt) {
          "WidgetEntity.createdAt is null - was it persisted?"
        },
      updatedAt =
        requireNotNull(entity.updatedAt) {
          "WidgetEntity.updatedAt is null - was it persisted?"
        },
      updatedBy = entity.updatedBy,
      name = entity.name,
      quantity = entity.quantity,
    )
}
