package io.github.ankushtripathi.common.security.context

/**
 * MDC key names set by [io.github.ankushtripathi.common.security.filter.SecurityContextFilter]
 * for the duration of a request.
 */
object SecurityContextMdcKeys {
  const val PRINCIPAL_SUBJECT = "principal.subject"
}
