package io.github.ankushtripathi.common.security.authorization

/**
 * Requires a resolved [io.github.ankushtripathi.common.security.CurrentPrincipal] - any
 * authenticated caller, no role check - to reach this endpoint. [RequireRoles] already implies
 * this; only use it directly when there's no role requirement, just an identity requirement.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class Authenticated
