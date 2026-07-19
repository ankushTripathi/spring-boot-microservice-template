package io.github.ankushtripathi.setup.microservice.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.client.RestClient

/**
 * Test-only endpoint (not part of the Widget quartet): makes an outbound call, through the same
 * auto-configured [RestClient.Builder] `common.client.config.ClientAutoConfiguration` wraps, to a
 * caller-supplied downstream base URL. This is the only way to exercise `common.client`'s
 * auth-propagation end to end - `CurrentPrincipalAccessor`'s ThreadLocal is only populated during
 * a real inbound servlet request, so a test can't reach this behavior by calling a service method
 * directly.
 */
@RestController
class DownstreamProxyTestController(private val restClientBuilder: RestClient.Builder) {
  @GetMapping("/_test/proxy")
  fun proxy(
    @RequestParam downstreamBaseUrl: String,
    @RequestParam(defaultValue = "/") path: String,
  ): ResponseEntity<String> =
    restClientBuilder.baseUrl(downstreamBaseUrl).build()
      .get()
      .uri(path)
      .retrieve()
      .toEntity(String::class.java)
}
