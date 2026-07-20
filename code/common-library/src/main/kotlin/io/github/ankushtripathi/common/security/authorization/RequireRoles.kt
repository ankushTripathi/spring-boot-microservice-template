package io.github.ankushtripathi.common.security.authorization

/**
 * Requires a resolved [io.github.ankushtripathi.common.security.CurrentPrincipal] carrying at
 * least one of [roles] (or all of them, if [matchAll] is `true`) to reach this endpoint. Implies
 * [Authenticated] - a request with no usable principal is rejected with `401` before roles are
 * even compared. A method-level annotation always wins over a class-level one.
 */
@Target(AnnotationTarget.FUNCTION, AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
annotation class RequireRoles(
  vararg val roles: String,
  val matchAll: Boolean = false,
)
