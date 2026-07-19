package io.github.ankushtripathi.common.security.jwt

import java.util.Base64

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper

import io.github.ankushtripathi.common.security.CurrentPrincipal

private const val JWT_SEGMENT_COUNT = 3
private const val BEARER_PREFIX = "Bearer "

/**
 * Extracts a [CurrentPrincipal] from an `Authorization: Bearer <jwt>` header by decoding the
 * JWT's payload segment as JSON.
 *
 * **The signature is never verified** - this backs [GatewayTrustedJwtVerifier]
 * (`common.security.verification-mode: gateway`), so the result is only as trustworthy as the
 * network path in front of this service. For local signature verification use
 * [JwksJwtVerifier] instead, the default mode.
 *
 * Fails open on any malformed input — returns `null` rather than throwing, so a missing or
 * invalid token never breaks the request.
 */
object UnverifiedJwtClaimsExtractor {
  private val objectMapper = ObjectMapper()

  fun extract(
    authorizationHeader: String?,
    rolesClaim: String,
  ): CurrentPrincipal? {
    val token = bearerToken(authorizationHeader) ?: return null
    val claims = claimsOf(token) ?: return null
    return principalOf(token, claims, rolesClaim)
  }

  private fun bearerToken(header: String?): String? {
    if (header == null || !header.startsWith(BEARER_PREFIX, ignoreCase = true)) return null
    return header.substring(BEARER_PREFIX.length).trim()
  }

  private fun claimsOf(token: String): Map<String, Any?>? {
    val segments = token.split(".")
    if (segments.size != JWT_SEGMENT_COUNT) return null
    return decodeClaims(segments[1])
  }

  private fun principalOf(
    token: String,
    claims: Map<String, Any?>,
    rolesClaim: String,
  ): CurrentPrincipal? {
    val subject = claims["sub"] as? String ?: return null
    val roles = (claims[rolesClaim] as? List<*>)?.filterIsInstance<String>()?.toSet() ?: emptySet()
    return CurrentPrincipal(subject = subject, roles = roles, rawToken = token)
  }

  private fun decodeClaims(payloadSegment: String): Map<String, Any?>? =
    runCatching {
      val decoded = Base64.getUrlDecoder().decode(payloadSegment)
      objectMapper.readValue(decoded, object : TypeReference<Map<String, Any?>>() {})
    }.getOrNull()
}
