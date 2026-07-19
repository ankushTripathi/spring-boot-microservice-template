package io.github.ankushtripathi.common.security

/**
 * The caller identity resolved for the current request, extracted from an unverified JWT — see
 * [io.github.ankushtripathi.common.security.jwt.UnverifiedJwtClaimsExtractor]. Never use this for
 * authorization decisions; it carries no proof the claims are genuine.
 */
data class CurrentPrincipal(
  val subject: String,
  val roles: Set<String> = emptySet(),
  val rawToken: String?,
)
