package io.github.ankushtripathi.setup.microservice.repository

import java.util.UUID

import org.springframework.data.jpa.repository.JpaRepository

import io.github.ankushtripathi.setup.microservice.entity.WidgetEntity

interface WidgetRepository : JpaRepository<WidgetEntity, UUID> {
  fun existsByName(name: String): Boolean
}
