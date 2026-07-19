package io.github.ankushtripathi.common.security

/**
 * Read-only access to the [CurrentPrincipal] resolved for the request currently being handled on
 * this thread, or `null` if no `Authorization` header was present or it could not be parsed.
 */
interface CurrentPrincipalAccessor {
  fun current(): CurrentPrincipal?
}
