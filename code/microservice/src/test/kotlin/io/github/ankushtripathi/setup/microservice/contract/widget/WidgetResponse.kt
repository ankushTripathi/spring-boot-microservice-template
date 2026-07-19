package io.github.ankushtripathi.setup.microservice.contract.widget

import java.time.Instant
import java.util.UUID

import io.github.ankushtripathi.common.contract.BaseResponse

data class WidgetResponse(
  override val id: UUID,
  override val createdAt: Instant,
  override val updatedAt: Instant,
  override val updatedBy: String?,
  val name: String,
  val quantity: Int,
) : BaseResponse(id, createdAt, updatedAt, updatedBy)
