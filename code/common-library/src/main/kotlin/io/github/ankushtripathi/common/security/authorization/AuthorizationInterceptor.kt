package io.github.ankushtripathi.common.security.authorization

import org.springframework.core.annotation.AnnotatedElementUtils
import org.springframework.util.AntPathMatcher
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.HandlerInterceptor

import io.github.ankushtripathi.common.exception.ForbiddenException
import io.github.ankushtripathi.common.exception.UnauthorizedException
import io.github.ankushtripathi.common.exception.code.StandardErrorCodes
import io.github.ankushtripathi.common.security.CurrentPrincipal
import io.github.ankushtripathi.common.security.CurrentPrincipalAccessor
import io.github.ankushtripathi.common.security.authorization.config.AuthorizationProperties
import io.github.ankushtripathi.common.security.authorization.config.DefaultPolicy
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse

/**
 * The actual authorization gate: enforces [RequireRoles]/[Authenticated]/[PermitAll] on every
 * Spring MVC handler method, reading the principal
 * [io.github.ankushtripathi.common.security.filter.SecurityContextFilter] already resolved
 * earlier in the filter chain via [accessor]. Unlike that filter, this interceptor **does**
 * reject requests - [UnauthorizedException] (`401`, no usable principal) or [ForbiddenException]
 * (`403`, principal present but missing a required role), both of which flow through the same
 * `GlobalExceptionHandler` as every other application exception, since exceptions thrown from
 * `HandlerInterceptor.preHandle` are caught by Spring MVC's normal exception-resolver chain.
 */
class AuthorizationInterceptor(
  private val accessor: CurrentPrincipalAccessor,
  private val properties: AuthorizationProperties,
) : HandlerInterceptor {
  private val pathMatcher = AntPathMatcher()

  override fun preHandle(
    request: HttpServletRequest,
    response: HttpServletResponse,
    handler: Any,
  ): Boolean {
    val handlerMethod = handler as? HandlerMethod ?: return true
    val requireRoles = findAnnotation(handlerMethod, RequireRoles::class.java)

    when {
      matchesAnyPath(properties.permitPaths, request) ->
        Unit
      findAnnotation(handlerMethod, PermitAll::class.java) != null ->
        Unit
      requireRoles != null ->
        enforceRoles(requireRoles)
      findAnnotation(handlerMethod, Authenticated::class.java) != null ->
        requireAuthenticated()
      matchesAnyPath(properties.authenticatedPaths, request) ->
        requireAuthenticated()
      else ->
        enforceDefaultPolicy()
    }
    return true
  }

  private fun matchesAnyPath(
    patterns: List<String>,
    request: HttpServletRequest,
  ): Boolean = patterns.any { pathMatcher.match(it, request.requestURI) }

  private fun enforceDefaultPolicy() {
    when (properties.defaultPolicy) {
      DefaultPolicy.PERMIT_ALL -> Unit
      DefaultPolicy.AUTHENTICATED -> requireAuthenticated()
      DefaultPolicy.DENY_ALL ->
        throw ForbiddenException(
          StandardErrorCodes.Security.AuthorizationError,
          "No authorization rule is declared for this endpoint and the default policy is deny-all",
        )
    }
  }

  private fun enforceRoles(requireRoles: RequireRoles) {
    val principal = requireAuthenticated()
    val matches =
      requireRoles.roles.isEmpty() ||
        if (requireRoles.matchAll) {
          requireRoles.roles.all { it in principal.roles }
        } else {
          requireRoles.roles.any { it in principal.roles }
        }
    if (!matches) {
      throw ForbiddenException(
        StandardErrorCodes.Security.AuthorizationError,
        "Principal '${principal.subject}' lacks a required role for this endpoint",
      )
    }
  }

  private fun requireAuthenticated(): CurrentPrincipal =
    accessor.current() ?: throw UnauthorizedException(
      StandardErrorCodes.Security.AuthenticationError,
      "This endpoint requires an authenticated caller",
    )

  private fun <A : Annotation> findAnnotation(
    handlerMethod: HandlerMethod,
    type: Class<A>,
  ): A? =
    AnnotatedElementUtils.findMergedAnnotation(handlerMethod.method, type)
      ?: AnnotatedElementUtils.findMergedAnnotation(handlerMethod.beanType, type)
}
