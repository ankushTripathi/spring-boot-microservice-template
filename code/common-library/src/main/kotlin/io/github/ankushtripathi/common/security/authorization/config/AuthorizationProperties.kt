package io.github.ankushtripathi.common.security.authorization.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Toggles for [io.github.ankushtripathi.common.security.authorization.AuthorizationInterceptor],
 * the enforcement layer that sits on top of
 * [io.github.ankushtripathi.common.security.filter.SecurityContextFilter]'s principal resolution.
 * [defaultPolicy] governs handler methods carrying none of
 * [io.github.ankushtripathi.common.security.authorization.RequireRoles],
 * [io.github.ankushtripathi.common.security.authorization.Authenticated], or
 * [io.github.ankushtripathi.common.security.authorization.PermitAll]:
 * - `permit_all` (default) - unannotated endpoints behave exactly as before this interceptor
 *   existed. Preserves this template's existing endpoints/tests unchanged; annotate individual
 *   endpoints to lock them down.
 * - `authenticated` - unannotated endpoints require any resolved principal.
 * - `deny_all` - unannotated endpoints are rejected outright; every reachable endpoint must be
 *   explicitly annotated. The strictest option, best suited to a service being hardened from
 *   scratch rather than one with existing open endpoints.
 *
 * [permitPaths] and [authenticatedPaths] apply ahead of both annotations and [defaultPolicy] -
 * they exist for endpoints this interceptor can't annotate directly (actuator's synthetic
 * handler methods carry no application annotations at all), so their access decision has to be
 * path-based instead.
 */
@ConfigurationProperties(prefix = "common.security.authorization")
data class AuthorizationProperties(
  val enabled: Boolean = true,
  val defaultPolicy: DefaultPolicy = DefaultPolicy.PERMIT_ALL,
  val permitPaths: List<String> =
    listOf("/actuator/health", "/actuator/health/**", "/actuator/info"),
  val authenticatedPaths: List<String> = listOf("/actuator/**"),
)

/** See [AuthorizationProperties.defaultPolicy] for what each value means. */
enum class DefaultPolicy {
  PERMIT_ALL,
  AUTHENTICATED,
  DENY_ALL,
}
