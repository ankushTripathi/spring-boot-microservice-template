package io.github.ankushtripathi.setup.microservice.entity

import io.github.ankushtripathi.common.persistence.AuditableEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

private const val NAME_MAX_LENGTH = 100

@Entity
@Table(name = "widget")
class WidgetEntity(
  @Column(nullable = false, unique = true, length = NAME_MAX_LENGTH)
  var name: String,
  @Column(nullable = false)
  var quantity: Int,
) : AuditableEntity()
