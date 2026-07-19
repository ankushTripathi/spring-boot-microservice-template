package io.github.ankushtripathi.common.security.jwt

import java.security.Key
import java.security.PublicKey
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.atomic.AtomicReference

import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper

import io.github.ankushtripathi.common.security.CurrentPrincipal
import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Jwks

private const val JWT_SEGMENT_COUNT = 3
private const val BEARER_PREFIX = "Bearer "
private const val CONNECT_TIMEOUT_MILLIS = 2_000
private const val READ_TIMEOUT_MILLIS = 2_000
private const val MIN_REFRESH_INTERVAL_SECONDS = 5L
private val MIN_REFRESH_INTERVAL: Duration = Duration.ofSeconds(MIN_REFRESH_INTERVAL_SECONDS)

/**
 * Verifies a JWT's signature against a JWKS fetched from `jwk-set-uri`, backing the default
 * `common.security.verification-mode: jwks`. Unlike [GatewayTrustedJwtVerifier], a
 * [CurrentPrincipal] resolved here is actually trustworthy for authorization decisions - this
 * service checked the signature itself, it isn't relying on a gateway having done so.
 *
 * Keys are cached in memory by `kid` and only refetched on an unknown `kid`, at most once every
 * [MIN_REFRESH_INTERVAL] (whether the refetch succeeds or not) - a bogus, rotated, or unreachable
 * key set shouldn't be able to make this service hammer the IdP on every request. The fetch is
 * deliberately a plain [RestClient] rather than the app's customized downstream client builder:
 * this is infrastructure traffic to the IdP, not a business call, and must never pick up the
 * outbound auth-propagation interceptor that would otherwise leak the caller's own bearer token to
 * the IdP.
 *
 * Any failure - unresolvable key, bad signature, expired/premature token, malformed input - fails
 * open (`null`), matching [JwtVerifier]'s contract; this never rejects the request itself. As a
 * side effect of real verification, expiry (`exp`)/not-before (`nbf`) are now also enforced, which
 * [UnverifiedJwtClaimsExtractor] never checked.
 */
class JwksJwtVerifier(
  private val jwkSetUri: String,
  private val rolesClaim: String,
  private val restClient: RestClient = defaultRestClient(),
) : JwtVerifier {
  private val objectMapper = ObjectMapper()
  private val cache = AtomicReference(KeyCache(emptyMap(), Instant.EPOCH))

  override fun verify(authorizationHeader: String?): CurrentPrincipal? =
    bearerToken(authorizationHeader)?.let { token ->
      kidOf(token)?.let { kid -> keyFor(kid) }?.let { key -> claimsOf(token, key) }
        ?.let { claims -> principalOf(token, claims) }
    }

  private fun principalOf(
    token: String,
    claims: Claims,
  ): CurrentPrincipal? =
    claims.subject?.let { subject ->
      val roles =
        (claims[rolesClaim] as? List<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
      CurrentPrincipal(subject = subject, roles = roles, rawToken = token)
    }

  private fun claimsOf(
    token: String,
    key: Key,
  ): Claims? =
    runCatching {
      Jwts.parser().verifyWith(key as PublicKey).build().parseSignedClaims(token).payload
    }.getOrNull()

  private fun keyFor(kid: String): Key? = cache.get().keysByKid[kid] ?: refresh().keysByKid[kid]

  @Synchronized
  private fun refresh(): KeyCache {
    val current = cache.get()
    if (Duration.between(current.fetchedAt, Instant.now()) < MIN_REFRESH_INTERVAL) return current
    val keysByKid =
      runCatching {
        val json =
          requireNotNull(restClient.get().uri(jwkSetUri).retrieve().body(String::class.java))
        Jwks.setParser().build().parse(json).getKeys().associate { it.id to it.toKey() }
      }.getOrDefault(current.keysByKid)
    return KeyCache(keysByKid, Instant.now()).also { cache.set(it) }
  }

  private fun bearerToken(header: String?): String? {
    if (header == null || !header.startsWith(BEARER_PREFIX, ignoreCase = true)) return null
    return header.substring(BEARER_PREFIX.length).trim()
  }

  private fun kidOf(token: String): String? {
    val segments = token.split(".")
    if (segments.size != JWT_SEGMENT_COUNT) return null
    return runCatching {
      val decoded = Base64.getUrlDecoder().decode(segments[0])
      val header = objectMapper.readValue(decoded, object : TypeReference<Map<String, Any?>>() {})
      header["kid"] as? String
    }.getOrNull()
  }

  private data class KeyCache(val keysByKid: Map<String, Key>, val fetchedAt: Instant)

  /** Builds the default [RestClient] used to fetch the JWKS - see the class doc for why. */
  companion object {
    private fun defaultRestClient(): RestClient {
      val requestFactory =
        SimpleClientHttpRequestFactory().apply {
          setConnectTimeout(CONNECT_TIMEOUT_MILLIS)
          setReadTimeout(READ_TIMEOUT_MILLIS)
        }
      return RestClient.builder().requestFactory(requestFactory).build()
    }
  }
}
