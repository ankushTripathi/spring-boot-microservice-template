package io.github.ankushtripathi.setup.microservice.widget

import java.util.UUID

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus

import io.github.ankushtripathi.common.exception.code.StandardErrorCodes
import io.github.ankushtripathi.commontest.contract.assertErrorResponseShape
import io.github.ankushtripathi.commontest.integration.BaseIntegrationTest
import io.github.ankushtripathi.commontest.rest.ApiResponse
import io.github.ankushtripathi.commontest.scenario.scenario
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetRequest
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetResponse

/**
 * Covers `GlobalExceptionHandler`'s branches that are reachable through Widget's own modeled
 * behavior. Two branches are deliberately *not* exercised here:
 * - `SQLException`'s sqlState-specific mapping (`SqlExceptionMapper`) never fires in practice for
 *   any Spring-Data-JPA-backed resource: Spring's persistence-exception-translation always
 *   converts a raw `SQLException` into a `DataAccessException` before `GlobalExceptionHandler`
 *   sees it. It's already covered directly by `SqlExceptionMapperTest` in `common-library`.
 * - `IllegalArgumentException`/`IllegalStateException`/the catch-all `Throwable` fallback have no
 *   natural trigger in Widget's CRUD flow - see `ExceptionHandlerWiringE2ETest` instead, which
 *   uses a dedicated test-only endpoint to prove those branches are wired without inventing fake
 *   business rules on Widget just to reach them.
 */
class WidgetExceptionMappingE2ETest : BaseIntegrationTest() {
  @Test
  fun `returns 404 with an ErrorResponse body for an unknown widget id`() {
    val response = restApi.get("/api/widgets/{id}", UUID.randomUUID()).asUser("alice").execute()
    response.assertErrorResponseShape(
      HttpStatus.NOT_FOUND,
      StandardErrorCodes.General.ResourceNotFound.getHexCode(),
    )
  }

  @Test
  fun `returns 400 with field-level details for a blank name`() {
    val response =
      restApi.post(
        "/api/widgets",
        WidgetRequest(name = "", quantity = 1),
      ).asUser("alice").execute()
    response.assertErrorResponseShape(
      HttpStatus.BAD_REQUEST,
      StandardErrorCodes.General.ValidationError.getHexCode(),
    )
    @Suppress("UNCHECKED_CAST")
    val details = response.errorResponse().details as Map<String, Any?>
    assertThat(details).containsKey("name")
  }

  @Test
  fun `returns 400 with details for every violated field at once`() {
    val response =
      restApi.post(
        "/api/widgets",
        WidgetRequest(name = "", quantity = -1),
      ).asUser("alice").execute()
    response.assertErrorResponseShape(
      HttpStatus.BAD_REQUEST,
      StandardErrorCodes.General.ValidationError.getHexCode(),
    )
    @Suppress("UNCHECKED_CAST")
    val details = response.errorResponse().details as Map<String, Any?>
    assertThat(details).containsKeys("name", "quantity")
  }

  @Test
  fun `returns 409 when a widget with the same name already exists`() {
    restApi.post(
      "/api/widgets",
      WidgetRequest(name = "duplicate-widget", quantity = 1),
    ).asUser("alice").execute()
    val response =
      restApi.post("/api/widgets", WidgetRequest(name = "duplicate-widget", quantity = 2))
        .asUser("alice")
        .execute()
    response.assertErrorResponseShape(
      HttpStatus.CONFLICT,
      StandardErrorCodes.General.Conflict.getHexCode(),
    )
  }

  @Test
  fun `returns 409 when renaming a widget to another widget's existing name`() {
    scenario(restApi) {
      given("two widgets exist with different names") {
        val source =
          api.post("/api/widgets", WidgetRequest(name = "rename-source", quantity = 1))
            .asUser("alice")
            .execute()
        api.post(
          "/api/widgets",
          WidgetRequest(name = "rename-target", quantity = 1),
        ).asUser("alice").execute()
        capture("sourceId", source.body<WidgetResponse>().id)
      }
      whenCalling("the first widget is renamed to the second widget's name") {
        val sourceId = recall<UUID>("sourceId")
        capture(
          "renameResponse",
          api.put(
            "/api/widgets/{id}",
            WidgetRequest(name = "rename-target", quantity = 1),
            sourceId,
          )
            .asUser("alice")
            .execute(),
        )
      }
      then("the rename is rejected as a conflict, not a raw DB error") {
        recall<ApiResponse>("renameResponse")
          .assertErrorResponseShape(
            HttpStatus.CONFLICT,
            StandardErrorCodes.General.Conflict.getHexCode(),
          )
      }
    }
  }

  @Test
  fun `a real unique-constraint violation maps to 500 with DB_ERROR`() {
    // A genuine two-thread race against `WidgetService`'s existsByName-then-insert TOCTOU
    // window was tried here and measured to be unreliable: on a local Postgres, one create's
    // full check-then-commit sequence finishes faster than a second real HTTP request can even
    // start its own check, so the race resolves to the intended 409 almost every run, not the
    // raw DB error. `WidgetUncheckedCreateTestController` bypasses the app-level check
    // entirely, so this test deterministically forces the real `DataIntegrityViolationException`
    // path instead of depending on timing.
    restApi.post(
      "/api/widgets",
      WidgetRequest(name = "unchecked-duplicate-widget", quantity = 1),
    )
      .asUser("alice")
      .execute()

    val response =
      restApi.post(
        "/_test/widgets/unchecked",
        WidgetRequest(name = "unchecked-duplicate-widget", quantity = 2),
      )
        .asUser("alice")
        .execute()

    response.assertErrorResponseShape(
      HttpStatus.INTERNAL_SERVER_ERROR,
      StandardErrorCodes.Database.DbError.getHexCode(),
    )
  }
}
