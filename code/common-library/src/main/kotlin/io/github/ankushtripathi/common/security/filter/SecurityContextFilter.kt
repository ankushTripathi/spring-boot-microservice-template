package io.github.ankushtripathi.common.security.filter

import org.slf4j.MDC
import org.springframework.web.filter.OncePerRequestFilter

import io.github.ankushtripathi.common.security.context.SecurityContextMdcKeys
import io.github.ankushtripathi.common.security.context.ThreadLocalCurrentPrincipalAccessor
import io.github.ankushtripathi.common.security.jwt.JwtVerifier
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse

/**
 * Resolves the request's [io.github.ankushtripathi.common.security.CurrentPrincipal] (if any)
 * from its `Authorization` header via [verifier] and makes it available for the duration of the
 * request via [ThreadLocalCurrentPrincipalAccessor], and adds the resolved subject to MDC so it
 * shows up in structured request logs. A missing, unparseable, or unverifiable header simply means
 * no principal for this request — the chain always proceeds; this filter is observability-only,
 * never an authorization gate.
 */
class SecurityContextFilter(
  private val accessor: ThreadLocalCurrentPrincipalAccessor,
  private val verifier: JwtVerifier,
) : OncePerRequestFilter() {
  override fun doFilterInternal(
    request: HttpServletRequest,
    response: HttpServletResponse,
    filterChain: FilterChain,
  ) {
    val principal = verifier.verify(request.getHeader("Authorization"))
    accessor.set(principal)
    if (principal != null) MDC.put(SecurityContextMdcKeys.PRINCIPAL_SUBJECT, principal.subject)
    try {
      filterChain.doFilter(request, response)
    } finally {
      if (principal != null) MDC.remove(SecurityContextMdcKeys.PRINCIPAL_SUBJECT)
      accessor.clear()
    }
  }
}
