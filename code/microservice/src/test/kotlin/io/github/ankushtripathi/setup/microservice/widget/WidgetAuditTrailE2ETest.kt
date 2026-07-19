package io.github.ankushtripathi.setup.microservice.widget

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus

import io.github.ankushtripathi.commontest.integration.BaseIntegrationTest
import io.github.ankushtripathi.commontest.rest.ApiResponse
import io.github.ankushtripathi.commontest.scenario.scenario
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetRequest
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetResponse

class WidgetAuditTrailE2ETest : BaseIntegrationTest() {
  @Test
  fun `records the creating and updating principal's subject as updatedBy`() {
    scenario(restApi) {
      given("a widget is created by alice") {
        val created =
          api.post("/api/widgets", WidgetRequest(name = "audit-widget", quantity = 1))
            .asUser("alice")
            .execute()
        capture("created", created.body<WidgetResponse>())
      }
      then("alice is recorded as updatedBy") {
        assertThat(recall<WidgetResponse>("created").updatedBy).isEqualTo("alice")
      }
      whenCalling("bob updates the same widget") {
        val created = recall<WidgetResponse>("created")
        capture(
          "updateResponse",
          api.put(
            "/api/widgets/{id}",
            WidgetRequest(name = "audit-widget", quantity = 2),
            created.id,
          )
            .asUser("bob")
            .execute(),
        )
      }
      then("bob replaces alice as updatedBy and updatedAt advances") {
        val created = recall<WidgetResponse>("created")
        val updated = recall<ApiResponse>("updateResponse").body<WidgetResponse>()
        assertThat(updated.updatedBy).isEqualTo("bob")
        assertThat(updated.updatedAt).isAfterOrEqualTo(created.updatedAt)
      }
    }
  }

  @Test
  fun `does not attribute the audit trail to a token it can't verify`() {
    val created =
      restApi.post("/api/widgets", WidgetRequest(name = "audit-widget-unverified", quantity = 1))
        .asUser("carol", signed = false)
        .execute()

    // SecurityContextFilter fails open - a token JwksJwtVerifier can't verify still isn't blocked -
    // but no principal is resolved for it, so JpaConfig's auditorAware falls back to "system"
    // rather than trusting the claimed (unverified) subject.
    assertThat(created.status).isEqualTo(HttpStatus.CREATED)
    assertThat(created.body<WidgetResponse>().updatedBy).isEqualTo("system")
  }
}
