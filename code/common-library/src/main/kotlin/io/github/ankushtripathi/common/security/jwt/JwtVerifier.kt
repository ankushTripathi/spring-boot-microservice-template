package io.github.ankushtripathi.common.security.jwt

import io.github.ankushtripathi.common.security.CurrentPrincipal

/**
 * Resolves a [CurrentPrincipal] from an `Authorization` header. Implementations decide how much
 * trust that principal deserves - see [JwksJwtVerifier] (verifies the signature locally) and
 * [GatewayTrustedJwtVerifier] (trusts that a gateway/IdP in front of this service already did) -
 * selected via `common.security.verification-mode`.
 *
 * Fails open: a missing, malformed, or otherwise unresolvable token returns `null` rather than
 * throwing, matching [io.github.ankushtripathi.common.security.filter.SecurityContextFilter]'s
 * contract of never blocking a request itself.
 *
 * Provide your own bean of this type to plug in something else entirely (Auth0/Okta SDK, a
 * different claims shape, etc.) - both default implementations back off via
 * `@ConditionalOnMissingBean`.
 */
interface JwtVerifier {
  fun verify(authorizationHeader: String?): CurrentPrincipal?
}
