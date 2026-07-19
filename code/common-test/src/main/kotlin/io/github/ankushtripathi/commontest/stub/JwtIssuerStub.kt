package io.github.ankushtripathi.commontest.stub

import io.github.ankushtripathi.commontest.jwt.JwtTestTokenFactory
import io.jsonwebtoken.security.Jwks
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest

private const val CONTENT_TYPE_HEADER = "Content-Type"
private const val JSON_CONTENT_TYPE = "application/json"

/**
 * A `MockWebServer`-backed stand-in JWKS endpoint serving [JwtTestTokenFactory]'s fixed test
 * keypair, so a `JwksJwtVerifier` pointed at [jwkSetUri] can verify [JwtTestTokenFactory.signed]
 * tokens end to end, the same way it would a real IdP's.
 *
 * Unlike [DownstreamStub]'s one-shot [MockWebServer.enqueue] queue, this answers every request
 * identically via a [Dispatcher] - it's meant to be started once and shared for a whole test JVM
 * (see `BaseIntegrationTest`'s singleton Postgres container for the same reasoning), not
 * started/stopped per test method.
 */
class JwtIssuerStub {
  private val server = MockWebServer()

  fun start() {
    val body = """{"keys":[${Jwks.json(JwtTestTokenFactory.publicJwk)}]}"""
    server.dispatcher =
      object : Dispatcher() {
        override fun dispatch(request: RecordedRequest): MockResponse =
          MockResponse()
            .addHeader(CONTENT_TYPE_HEADER, JSON_CONTENT_TYPE)
            .setBody(body)
      }
    server.start()
  }

  fun jwkSetUri(): String = server.url("/jwks").toString()
}
