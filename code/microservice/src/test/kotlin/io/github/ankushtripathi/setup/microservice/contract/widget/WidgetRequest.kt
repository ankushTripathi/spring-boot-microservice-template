package io.github.ankushtripathi.setup.microservice.contract.widget

import java.util.UUID

import io.github.ankushtripathi.common.validation.marker.OnCreateValidationGroup
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

private const val NAME_MAX_LENGTH = 100

data class WidgetRequest(
  val id: UUID? = null,
  @field:NotBlank(groups = [OnCreateValidationGroup::class])
  @field:Size(max = NAME_MAX_LENGTH)
  val name: String,
  // Ungrouped (Default group) - both OnCreate/OnUpdate extend Default, so this fires on both.
  // A `@NotNull` here would be dead code: Kotlin's non-nullable Int fails Jackson deserialization
  // before bean validation ever runs, so null/missing never reaches this constraint.
  @field:Min(0)
  val quantity: Int,
)
