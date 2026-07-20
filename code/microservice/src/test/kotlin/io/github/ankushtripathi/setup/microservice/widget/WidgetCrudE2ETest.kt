package io.github.ankushtripathi.setup.microservice.widget

import java.util.UUID

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus

import io.github.ankushtripathi.commontest.contract.assertPagedResponseShape
import io.github.ankushtripathi.commontest.integration.BaseIntegrationTest
import io.github.ankushtripathi.commontest.rest.ApiResponse
import io.github.ankushtripathi.commontest.scenario.scenario
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetRequest
import io.github.ankushtripathi.setup.microservice.contract.widget.WidgetResponse

class WidgetCrudE2ETest : BaseIntegrationTest() {
  @Test
  fun `creates and fetches a widget`() {
    scenario(restApi) {
      given("a new widget is created") {
        val response =
          api.post("/api/widgets", WidgetRequest(name = "crud-widget", quantity = 3))
            .asUser("alice")
            .execute()
        assertThat(response.status).isEqualTo(HttpStatus.CREATED)
        capture("widgetId", response.body<WidgetResponse>().id)
      }
      whenCalling("it is fetched by id") {
        val id = recall<UUID>("widgetId")
        capture("fetchResponse", api.get("/api/widgets/{id}", id).asUser("alice").execute())
      }
      then("the response matches what was created") {
        val response = recall<ApiResponse>("fetchResponse")
        assertThat(response.status).isEqualTo(HttpStatus.OK)
        val widget = response.body<WidgetResponse>()
        assertThat(widget.name).isEqualTo("crud-widget")
        assertThat(widget.quantity).isEqualTo(3)
      }
    }
  }

  @Test
  fun `lists a created widget in the paginated results`() {
    scenario(restApi) {
      given("a new widget is created") {
        api.post("/api/widgets", WidgetRequest(name = "crud-widget-pagination", quantity = 1))
          .asUser("alice")
          .execute()
      }
      then("it appears in the paginated list") {
        api.get(
          "/api/widgets",
        ).asUser("alice").execute().assertPagedResponseShape<WidgetResponse>()
      }
    }
  }

  @Test
  fun `updates a widget's name and quantity`() {
    scenario(restApi) {
      given("a new widget is created") {
        val created =
          api.post("/api/widgets", WidgetRequest(name = "crud-widget-update", quantity = 1))
            .asUser("alice")
            .execute()
        capture("widgetId", created.body<WidgetResponse>().id)
      }
      whenCalling("it is renamed and its quantity updated") {
        val id = recall<UUID>("widgetId")
        capture(
          "updateResponse",
          api.put(
            "/api/widgets/{id}",
            WidgetRequest(name = "crud-widget-update-renamed", quantity = 5),
            id,
          )
            .asUser("alice")
            .execute(),
        )
      }
      then("the update is reflected") {
        val updated = recall<ApiResponse>("updateResponse")
        assertThat(updated.status).isEqualTo(HttpStatus.OK)
        assertThat(updated.body<WidgetResponse>().quantity).isEqualTo(5)
      }
    }
  }

  @Test
  fun `deletes a widget so subsequent fetches 404`() {
    scenario(restApi) {
      given("a new widget is created") {
        val created =
          api.post("/api/widgets", WidgetRequest(name = "crud-widget-delete", quantity = 1))
            .asUser("alice")
            .execute()
        capture("widgetId", created.body<WidgetResponse>().id)
      }
      whenCalling("it is deleted by a user with the widget:admin role") {
        val id = recall<UUID>("widgetId")
        capture(
          "deleteResponse",
          api.delete("/api/widgets/{id}", id)
            .asUser("alice", roles = setOf("widget:admin"))
            .execute(),
        )
      }
      then("the delete succeeds and the widget is gone") {
        assertThat(
          recall<ApiResponse>("deleteResponse").status,
        ).isEqualTo(HttpStatus.NO_CONTENT)
        val id = recall<UUID>("widgetId")
        val afterDelete = api.get("/api/widgets/{id}", id).asUser("alice").execute()
        assertThat(afterDelete.status).isEqualTo(HttpStatus.NOT_FOUND)
      }
    }
  }
}
