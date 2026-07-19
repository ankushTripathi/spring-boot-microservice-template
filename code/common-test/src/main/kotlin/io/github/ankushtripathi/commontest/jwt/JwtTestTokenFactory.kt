package io.github.ankushtripathi.commontest.jwt

import java.security.KeyPair
import java.security.interfaces.RSAPublicKey
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date

import com.fasterxml.jackson.databind.ObjectMapper

import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Jwks

private const val DEFAULT_TOKEN_EXPIRY_MINUTES = 15L
private const val DEFAULT_ROLES_CLAIM = "roles"
private const val UNVERIFIED_TOKEN_SIGNATURE_SEGMENT = "unsigned"
private val UNVERIFIED_TOKEN_HEADER = mapOf("alg" to "none", "typ" to "JWT")

/** `kid` carried by every [JwtTestTokenFactory.signed] token - see [JwtIssuerStub]. */
const val TEST_JWT_KEY_ID = "common-test-key"

/**
 * Mints bearer tokens for exercising `SecurityContextFilter` end-to-end, instead of mocking
 * `CurrentPrincipalAccessor` directly - a real HTTP request carries a real `Authorization` header
 * and drives the actual filter/verifier code path.
 *
 * [unverified] matches exactly what `GatewayTrustedJwtVerifier` parses: a real 3-segment token
 * whose signature is never checked - use it to exercise `common.security.verification-mode:
 * gateway` (or a `JwksJwtVerifier` deliberately given a bad/absent token).
 *
 * [signed] mints a cryptographically real RS256 token, carrying [TEST_JWT_KEY_ID] as its `kid`,
 * against this factory's fixed test keypair. [publicJwk] exposes that keypair's public half so
 * [JwtIssuerStub] can serve it as a JWKS - pointing a `JwksJwtVerifier` at that stub lets it verify
 * these tokens end to end, the same way it would a real IdP's.
 */
object JwtTestTokenFactory {
  private val objectMapper = ObjectMapper()
  private val urlEncoder = Base64.getUrlEncoder().withoutPadding()
  private val signingKeyPair: KeyPair = Jwts.SIG.RS256.keyPair().build()

  val publicJwk =
    Jwks.builder().key(
      signingKeyPair.public as RSAPublicKey,
    ).id(TEST_JWT_KEY_ID).build()

  fun unverified(
    subject: String,
    roles: Set<String> = emptySet(),
    rolesClaim: String = DEFAULT_ROLES_CLAIM,
    extraClaims: Map<String, Any?> = emptyMap(),
  ): String {
    val payload = extraClaims + mapOf("sub" to subject, rolesClaim to roles.toList())
    val header = encodeSegment(UNVERIFIED_TOKEN_HEADER)
    val body = encodeSegment(payload)
    val signature = urlEncoder.encodeToString(UNVERIFIED_TOKEN_SIGNATURE_SEGMENT.toByteArray())
    return "$header.$body.$signature"
  }

  fun signed(
    subject: String,
    roles: Set<String> = emptySet(),
    rolesClaim: String = DEFAULT_ROLES_CLAIM,
    expiry: Duration = Duration.ofMinutes(DEFAULT_TOKEN_EXPIRY_MINUTES),
    extraClaims: Map<String, Any?> = emptyMap(),
  ): String {
    val now = Instant.now()
    val builder =
      Jwts.builder()
        .header().add("kid", TEST_JWT_KEY_ID).and()
        .subject(subject)
        .claim(rolesClaim, roles.toList())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(expiry)))
    extraClaims.forEach { (name, value) -> builder.claim(name, value) }
    return builder.signWith(signingKeyPair.private, Jwts.SIG.RS256).compact()
  }

  private fun encodeSegment(value: Any): String =
    urlEncoder.encodeToString(
      objectMapper.writeValueAsBytes(value),
    )
}
