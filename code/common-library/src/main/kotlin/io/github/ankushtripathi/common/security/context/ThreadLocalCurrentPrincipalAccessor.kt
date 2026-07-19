package io.github.ankushtripathi.common.security.context

import io.github.ankushtripathi.common.security.CurrentPrincipal
import io.github.ankushtripathi.common.security.CurrentPrincipalAccessor

/**
 * [CurrentPrincipalAccessor] backed by a [ThreadLocal], populated by
 * [io.github.ankushtripathi.common.security.filter.SecurityContextFilter] for the duration of a
 * request. Mutation ([set]/[clear]) is `internal` — only the filter that owns this thread's
 * request lifecycle should populate it; every other consumer only sees the read-only interface.
 */
class ThreadLocalCurrentPrincipalAccessor : CurrentPrincipalAccessor {
  private val principal = ThreadLocal<CurrentPrincipal?>()

  override fun current(): CurrentPrincipal? = principal.get()

  internal fun set(value: CurrentPrincipal?) {
    principal.set(value)
  }

  internal fun clear() {
    principal.remove()
  }
}
