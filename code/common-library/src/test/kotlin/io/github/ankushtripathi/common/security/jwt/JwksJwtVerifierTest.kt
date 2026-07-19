package io.github.ankushtripathi.common.security.jwt

import java.security.KeyPair
import java.security.interfaces.RSAPublicKey
import java.time.Duration
import java.time.Instant
import java.util.Date

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Jwks
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

private const val ROLES_CLAIM = "roles"
private const val KID = "test-key"
private const val CONTENT_TYPE_HEADER = "Content-Type"
private const val JSON_CONTENT_TYPE = "application/json"

class JwksJwtVerifierTest {
  private lateinit var server: MockWebServer
  private lateinit var verifier: JwksJwtVerifier
  private val keyPair: KeyPair = Jwts.SIG.RS256.keyPair().build()

  @BeforeEach
  fun setUp() {
    server = MockWebServer().apply { start() }
    verifier = JwksJwtVerifier(server.url("/jwks").toString(), ROLES_CLAIM)
  }

  @AfterEach
  fun tearDown() {
    server.shutdown()
  }

  @Test
  fun `verifies a token signed by the key matching its kid`() {
    enqueueJwkSet()
    val token = signedToken("alice", setOf("admin"), keyPair)

    val principal = verifier.verify("Bearer $token")

    assertEquals("alice", principal?.subject)
    assertEquals(setOf("admin"), principal?.roles)
  }

  @Test
  fun `returns null for a token whose signature does not match the key its kid names`() {
    enqueueJwkSet()
    val otherKeyPair = Jwts.SIG.RS256.keyPair().build()
    val token = signedToken("alice", emptySet(), otherKeyPair)

    assertNull(verifier.verify("Bearer $token"))
  }

  @Test
  fun `returns null for an expired token`() {
    enqueueJwkSet()
    val token =
      signedToken("alice", emptySet(), keyPair, expiresAt = Instant.now().minusSeconds(60))

    assertNull(verifier.verify("Bearer $token"))
  }

  @Test
  fun `returns null when the kid is unknown and the jwks has none matching`() {
    enqueueJwkSet()
    val token = signedToken("alice", emptySet(), keyPair, kid = "some-other-kid")

    assertNull(verifier.verify("Bearer $token"))
  }

  @Test
  fun `returns null for a null header`() {
    assertNull(verifier.verify(null))
  }

  @Test
  fun `only fetches the jwks once for repeated verifications of the same kid`() {
    enqueueJwkSet()
    val token = signedToken("alice", emptySet(), keyPair)

    verifier.verify("Bearer $token")
    verifier.verify("Bearer $token")

    assertEquals(1, server.requestCount)
  }

  private fun enqueueJwkSet() {
    val publicKey = keyPair.public as RSAPublicKey
    val jwk = Jwks.builder().key(publicKey).id(KID).build()
    // Jwk instances hold some internal fields (e.g. lazy thumbprint suppliers) that a generic
    // ObjectMapper can't serialize even though Jwk implements Map - Jwks.json(...) is jjwt's own
    // safe-serialization helper for exactly this, so build the set body from it directly.
    val body = """{"keys":[${Jwks.json(jwk)}]}"""
    server.enqueue(
      MockResponse()
        .addHeader(CONTENT_TYPE_HEADER, JSON_CONTENT_TYPE)
        .setBody(body),
    )
  }

  private fun signedToken(
    subject: String,
    roles: Set<String>,
    signingKeyPair: KeyPair,
    kid: String = KID,
    expiresAt: Instant = Instant.now().plus(Duration.ofMinutes(15)),
  ): String =
    Jwts.builder()
      .header().add("kid", kid).and()
      .subject(subject)
      .claim(ROLES_CLAIM, roles.toList())
      .expiration(Date.from(expiresAt))
      .signWith(signingKeyPair.private, Jwts.SIG.RS256)
      .compact()
}
