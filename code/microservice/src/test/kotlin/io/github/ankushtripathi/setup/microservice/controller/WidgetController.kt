package io.github.ankushtripathi.setup.microservice.controller

import java.util.UUID

import org.springframework.data.domain.Pageable
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

import io.github.ankushtripathi.common.contract.PagedResponse
import io.github.ankushtripathi.common.security.authorization.RequireRoles
import io.github.ankushtripathi.common.validation.marker.OnCreateValidationGroup
import io.github.ankushtripathi.common.validation.marker.OnUpdateValidationGroup
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetRequest
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetResponse
import io.github.ankushtripathi.setup.microservice.mapper.WidgetMapper
import io.github.ankushtripathi.setup.microservice.service.WidgetService

@RestController
@RequestMapping("/api/widgets")
class WidgetController(
  private val service: WidgetService,
  private val mapper: WidgetMapper,
) {
  @PostMapping
  fun create(
    @Validated(OnCreateValidationGroup::class) @RequestBody request: WidgetRequest,
  ): ResponseEntity<WidgetResponse> {
    val created = service.create(mapper.toDomain(request))
    return ResponseEntity.status(HttpStatus.CREATED).body(mapper.toResponse(created))
  }

  @GetMapping("/{id}")
  fun get(
    @PathVariable id: UUID,
  ): WidgetResponse = mapper.toResponse(service.get(id))

  @GetMapping
  fun list(pageable: Pageable): PagedResponse<WidgetResponse> =
    mapper.toPagedResponse(service.list(pageable))

  @PutMapping("/{id}")
  fun update(
    @PathVariable id: UUID,
    @Validated(OnUpdateValidationGroup::class) @RequestBody request: WidgetRequest,
  ): WidgetResponse = mapper.toResponse(service.update(id, mapper.toDomain(request)))

  // A demonstration of AuthorizationInterceptor's per-endpoint enforcement: everything else on
  // this controller keeps `common.security.authorization.default-policy`'s default (permit-all),
  // but this destructive operation requires a role. See WidgetAuthorizationE2ETest.
  @RequireRoles("widget:admin")
  @DeleteMapping("/{id}")
  fun delete(
    @PathVariable id: UUID,
  ): ResponseEntity<Void> {
    service.delete(id)
    return ResponseEntity.noContent().build()
  }
}
