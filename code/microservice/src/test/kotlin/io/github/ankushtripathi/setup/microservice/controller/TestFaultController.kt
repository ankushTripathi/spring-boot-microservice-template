package io.github.ankushtripathi.setup.microservice.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

private const val FAULT_ILLEGAL_ARGUMENT = "illegal-argument"
private const val FAULT_ILLEGAL_STATE = "illegal-state"
private const val FAULT_UNEXPECTED = "unexpected"

/** Marks a deliberately forced, otherwise-unmapped failure from [TestFaultController]. */
private class ForcedTestFailure(message: String) : RuntimeException(message)

/**
 * Test-only endpoint (not part of the Widget quartet): deliberately throws, on demand, one of the
 * `GlobalExceptionHandler` branches that Widget's own CRUD flow never naturally reaches
 * ([IllegalArgumentException]/[IllegalStateException] via `handleCommonExceptions`, and the
 * catch-all `Throwable` fallback via `handleUnexpectedException`). Those branches are already
 * unit-tested directly against `GlobalExceptionHandler`; this endpoint exists only to prove they're
 * actually *wired* - reachable and correctly serialized - over a real HTTP round trip, mirroring
 * why [DownstreamProxyTestController] exists for `common.client`.
 */
@RestController
class TestFaultController {
  @GetMapping("/_test/fault")
  fun fault(
    @RequestParam type: String,
  ): ResponseEntity<Void> {
    val failure: Throwable =
      when (type) {
        FAULT_ILLEGAL_ARGUMENT -> IllegalArgumentException("forced illegal argument")
        FAULT_ILLEGAL_STATE -> IllegalStateException("forced illegal state")
        FAULT_UNEXPECTED -> ForcedTestFailure("forced unexpected failure")
        else -> IllegalArgumentException("unknown fault type: $type")
      }
    throw failure
  }
}
