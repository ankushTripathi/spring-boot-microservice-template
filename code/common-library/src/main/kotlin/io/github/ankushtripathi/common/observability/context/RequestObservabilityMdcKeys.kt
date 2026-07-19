package io.github.ankushtripathi.common.observability.context

/**
 * MDC key names set by the request observability filter for the duration of a request.
 */
object RequestObservabilityMdcKeys {
  const val HTTP_METHOD = "http.method"
  const val HTTP_PATH = "http.path"
}
