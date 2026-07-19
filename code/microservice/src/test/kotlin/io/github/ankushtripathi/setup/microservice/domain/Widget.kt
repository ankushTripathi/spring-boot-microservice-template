package io.github.ankushtripathi.setup.microservice.domain

import java.util.UUID

/**
 * Throwaway sample resource, test-only: exists purely to give the `common-test` DSL/scenario
 * builder something real to exercise over HTTP (CRUD, pagination, audit trail, exception
 * mapping). Never shipped in `main`.
 */
data class Widget(
  val id: UUID? = null,
  val name: String,
  val quantity: Int,
)
