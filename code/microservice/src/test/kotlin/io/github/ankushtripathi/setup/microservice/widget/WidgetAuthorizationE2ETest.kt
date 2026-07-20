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
 * Proves `AuthorizationInterceptor` actually rejects requests, unlike `SecurityContextFilter`
 * (which stays observability-only/fail-open by design - see `WidgetAuditTrailE2ETest`). Targets
 * `DELETE /api/widgets/{id}`, the one Widget endpoint annotated `@RequireRoles("widget:admin")`.
 */
class WidgetAuthorizationE2ETest : BaseIntegrationTest() {
  @Test
  fun `rejects a delete with no Authorization header at all with 401`() {
    val response = restApi.delete("/api/widgets/{id}", UUID.randomUUID()).execute()
    response.assertErrorResponseShape(
      HttpStatus.UNAUTHORIZED,
      StandardErrorCodes.Security.AuthenticationError.getHexCode(),
    )
  }

  @Test
  fun `rejects a delete from an authenticated caller missing the required role with 403`() {
    scenario(restApi) {
      given("a widget exists") {
        val created =
          api.post("/api/widgets", WidgetRequest(name = "authz-widget-forbidden", quantity = 1))
            .asUser("alice")
            .execute()
        capture("widgetId", created.body<WidgetResponse>().id)
      }
      whenCalling("a caller without widget:admin tries to delete it") {
        val id = recall<UUID>("widgetId")
        capture("deleteResponse", api.delete("/api/widgets/{id}", id).asUser("alice").execute())
      }
      then("the delete is rejected with 403, not silently allowed") {
        recall<ApiResponse>("deleteResponse").assertErrorResponseShape(
          HttpStatus.FORBIDDEN,
          StandardErrorCodes.Security.AuthorizationError.getHexCode(),
        )
      }
    }
  }

  @Test
  fun `allows a delete from a caller carrying the required role`() {
    scenario(restApi) {
      given("a widget exists") {
        val created =
          api.post("/api/widgets", WidgetRequest(name = "authz-widget-allowed", quantity = 1))
            .asUser("alice")
            .execute()
        capture("widgetId", created.body<WidgetResponse>().id)
      }
      whenCalling("a caller with widget:admin deletes it") {
        val id = recall<UUID>("widgetId")
        capture(
          "deleteResponse",
          api.delete("/api/widgets/{id}", id)
            .asUser("alice", roles = setOf("widget:admin"))
            .execute(),
        )
      }
      then("the delete succeeds") {
        assertThat(recall<ApiResponse>("deleteResponse").status).isEqualTo(HttpStatus.NO_CONTENT)
      }
    }
  }
}
