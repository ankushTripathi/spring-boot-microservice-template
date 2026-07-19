package io.github.ankushtripathi.setup.microservice.exception

import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes
import io.github.ankushtripathi.commontest.contract.assertErrorResponseShape
import io.github.ankushtripathi.commontest.integration.BaseIntegrationTest

/**
 * Widget's own CRUD flow never naturally throws [IllegalArgumentException]/[IllegalStateException]
 * or an unmapped [Throwable] - see [io.github.ankushtripathi.setup.microservice.controller.TestFaultController]
 * for why a dedicated endpoint exists to reach these `GlobalExceptionHandler` branches at all. The
 * branch logic itself (status/error-code mapping) is already covered by
 * `GlobalExceptionHandlerTest` in `common-library`; this class only proves the wiring - that a real
 * request reaches the right handler and serializes to the documented [io.github.ankushtripathi.common.exception.model.ErrorResponse]
 * shape - not the mapping logic itself.
 */
class ExceptionHandlerWiringE2ETest : BaseIntegrationTest() {
  @Test
  fun `an IllegalArgumentException maps to 400 with BAD_REQUEST`() {
    val response =
      restApi.get(
        "/_test/fault?type={type}",
        "illegal-argument",
      ).asUser("alice").execute()
    response.assertErrorResponseShape(
      HttpStatus.BAD_REQUEST,
      StandardErrorCodes.General.BadRequest.getHexCode(),
    )
  }

  @Test
  fun `an IllegalStateException maps to 400 with BAD_REQUEST`() {
    val response =
      restApi.get(
        "/_test/fault?type={type}",
        "illegal-state",
      ).asUser("alice").execute()
    response.assertErrorResponseShape(
      HttpStatus.BAD_REQUEST,
      StandardErrorCodes.General.BadRequest.getHexCode(),
    )
  }

  @Test
  fun `an unmapped exception falls through the catch-all to 500 with UNKNOWN_ERROR`() {
    val response =
      restApi.get(
        "/_test/fault?type={type}",
        "unexpected",
      ).asUser("alice").execute()
    response.assertErrorResponseShape(
      HttpStatus.INTERNAL_SERVER_ERROR,
      StandardErrorCodes.Unknown.UnknownError.getHexCode(),
    )
  }
}
