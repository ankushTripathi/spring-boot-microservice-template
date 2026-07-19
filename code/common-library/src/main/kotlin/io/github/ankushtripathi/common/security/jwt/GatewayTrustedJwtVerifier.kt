package io.github.ankushtripathi.common.security.jwt

import io.github.ankushtripathi.common.security.CurrentPrincipal

/**
 * Backs `common.security.verification-mode: gateway` - trusts that whatever put this token on the
 * request already authenticated the caller (an API gateway, a service mesh sidecar, an ingress
 * OIDC filter, ...) and only reads its claims via [UnverifiedJwtClaimsExtractor]. This service
 * never checks the signature itself, so it is only as trustworthy as the network path in front of
 * it - use this mode only when that path is guaranteed (e.g. the service isn't reachable except
 * through the gateway). Otherwise prefer [JwksJwtVerifier], the default.
 */
class GatewayTrustedJwtVerifier(private val rolesClaim: String) : JwtVerifier {
  override fun verify(authorizationHeader: String?): CurrentPrincipal? =
    UnverifiedJwtClaimsExtractor.extract(authorizationHeader, rolesClaim)
}
