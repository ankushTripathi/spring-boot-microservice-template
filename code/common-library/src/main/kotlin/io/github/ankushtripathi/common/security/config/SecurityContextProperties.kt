package io.github.ankushtripathi.common.security.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Toggles for the security-context auto-configuration shipped by common-library.
 *
 * [verificationMode] picks how the resolved [io.github.ankushtripathi.common.security.CurrentPrincipal]
 * earns its trust:
 * - `jwks` (default) - this service verifies the token's signature itself against [jwkSetUri]
 *   (see [io.github.ankushtripathi.common.security.jwt.JwksJwtVerifier]). No external IdP is
 *   required beyond a JWKS endpoint to point at; the resolved principal is trustworthy for
 *   authorization decisions in application code.
 * - `gateway` - this service trusts that a gateway/IdP in front of it already verified the token
 *   and only reads its claims (see
 *   [io.github.ankushtripathi.common.security.jwt.GatewayTrustedJwtVerifier]). Switch to this mode
 *   when the service is only ever reachable through that gateway - drop `jwk-set-uri` and set
 *   `common.security.verification-mode: gateway`. The resolved principal is then only as
 *   trustworthy as that network path, since this service never checks the signature itself.
 *
 * Either default backs off (`@ConditionalOnMissingBean`) if you supply your own
 * [io.github.ankushtripathi.common.security.jwt.JwtVerifier] bean - e.g. one backed by an
 * Auth0/Okta SDK, or a different claims shape entirely.
 */
@ConfigurationProperties(prefix = "common.security")
data class SecurityContextProperties(
  val enabled: Boolean = true,
  val rolesClaim: String = "roles",
  val verificationMode: VerificationMode = VerificationMode.JWKS,
  val jwkSetUri: String? = null,
)

/** See [SecurityContextProperties.verificationMode] for what each value means. */
enum class VerificationMode {
  JWKS,
  GATEWAY,
}
