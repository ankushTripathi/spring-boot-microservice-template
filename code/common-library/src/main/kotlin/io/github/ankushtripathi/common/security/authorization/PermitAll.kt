package io.github.ankushtripathi.common.security.authorization

/**
 * Marks an endpoint (or every endpoint in a controller) as reachable without a resolved
 * [io.github.ankushtripathi.common.security.CurrentPrincipal], overriding
 * `common.security.authorization.default-policy` and any class-level [RequireRoles]/[Authenticated].
 * A method-level annotation always wins over a class-level one.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class PermitAll
