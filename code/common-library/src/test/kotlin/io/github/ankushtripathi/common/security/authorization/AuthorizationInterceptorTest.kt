package io.github.ankushtripathi.common.security.authorization

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.web.method.HandlerMethod

import io.github.ankushtripathi.common.exception.ForbiddenException
import io.github.ankushtripathi.common.exception.UnauthorizedException
import io.github.ankushtripathi.common.security.CurrentPrincipal
import io.github.ankushtripathi.common.security.authorization.config.AuthorizationProperties
import io.github.ankushtripathi.common.security.authorization.config.DefaultPolicy
import io.github.ankushtripathi.common.security.context.ThreadLocalCurrentPrincipalAccessor

private class FakeController {
  fun unannotated() = Unit

  @PermitAll
  fun permitAll() = Unit

  @Authenticated
  fun authenticated() = Unit

  @RequireRoles("widget:admin")
  fun requiresAdminRole() = Unit

  @RequireRoles("widget:reader", "widget:admin")
  fun requiresAnyOfTwoRoles() = Unit

  @RequireRoles("widget:reader", "widget:admin", matchAll = true)
  fun requiresBothRoles() = Unit
}

class AuthorizationInterceptorTest {
  private val accessor = ThreadLocalCurrentPrincipalAccessor()
  private val request = MockHttpServletRequest("GET", "/api/widgets")
  private val response = MockHttpServletResponse()

  @Test
  fun `permit-all endpoints are reachable with no principal at all`() {
    val interceptor = interceptor(AuthorizationProperties())

    assertTrue(interceptor.preHandle(request, response, handlerFor("permitAll")))
  }

  @Test
  fun `authenticated endpoints reject a request with no resolved principal`() {
    val interceptor = interceptor(AuthorizationProperties())

    assertThrows(UnauthorizedException::class.java) {
      interceptor.preHandle(request, response, handlerFor("authenticated"))
    }
  }

  @Test
  fun `authenticated endpoints pass once a principal is resolved`() {
    val interceptor = interceptor(AuthorizationProperties())
    accessor.set(CurrentPrincipal(subject = "alice", rawToken = null))

    assertTrue(interceptor.preHandle(request, response, handlerFor("authenticated")))
  }

  @Test
  fun `require-roles rejects with 401 before checking roles when unauthenticated`() {
    val interceptor = interceptor(AuthorizationProperties())

    assertThrows(UnauthorizedException::class.java) {
      interceptor.preHandle(request, response, handlerFor("requiresAdminRole"))
    }
  }

  @Test
  fun `require-roles rejects with 403 when the principal lacks the role`() {
    val interceptor = interceptor(AuthorizationProperties())
    accessor.set(
      CurrentPrincipal(subject = "alice", roles = setOf("widget:reader"), rawToken = null),
    )

    assertThrows(ForbiddenException::class.java) {
      interceptor.preHandle(request, response, handlerFor("requiresAdminRole"))
    }
  }

  @Test
  fun `require-roles passes when the principal carries the role`() {
    val interceptor = interceptor(AuthorizationProperties())
    accessor.set(
      CurrentPrincipal(subject = "alice", roles = setOf("widget:admin"), rawToken = null),
    )

    assertTrue(interceptor.preHandle(request, response, handlerFor("requiresAdminRole")))
  }

  @Test
  fun `require-roles with matchAll false accepts any one of the listed roles`() {
    val interceptor = interceptor(AuthorizationProperties())
    accessor.set(
      CurrentPrincipal(subject = "alice", roles = setOf("widget:reader"), rawToken = null),
    )

    assertTrue(interceptor.preHandle(request, response, handlerFor("requiresAnyOfTwoRoles")))
  }

  @Test
  fun `require-roles with matchAll true rejects when only one of the listed roles is present`() {
    val interceptor = interceptor(AuthorizationProperties())
    accessor.set(
      CurrentPrincipal(subject = "alice", roles = setOf("widget:reader"), rawToken = null),
    )

    assertThrows(ForbiddenException::class.java) {
      interceptor.preHandle(request, response, handlerFor("requiresBothRoles"))
    }
  }

  @Test
  fun `unannotated endpoints permit all by default`() {
    val interceptor = interceptor(AuthorizationProperties())

    assertTrue(interceptor.preHandle(request, response, handlerFor("unannotated")))
  }

  @Test
  fun `unannotated endpoints require authentication under the authenticated default policy`() {
    val interceptor =
      interceptor(AuthorizationProperties(defaultPolicy = DefaultPolicy.AUTHENTICATED))

    assertThrows(UnauthorizedException::class.java) {
      interceptor.preHandle(request, response, handlerFor("unannotated"))
    }
  }

  @Test
  fun `unannotated endpoints are rejected outright under the deny-all default policy`() {
    val interceptor = interceptor(AuthorizationProperties(defaultPolicy = DefaultPolicy.DENY_ALL))

    assertThrows(ForbiddenException::class.java) {
      interceptor.preHandle(request, response, handlerFor("unannotated"))
    }
  }

  @Test
  fun `permit-paths bypass the gate even under the deny-all default policy`() {
    val interceptor =
      interceptor(
        AuthorizationProperties(
          defaultPolicy = DefaultPolicy.DENY_ALL,
          permitPaths = listOf("/api/widgets"),
        ),
      )

    assertTrue(interceptor.preHandle(request, response, handlerFor("unannotated")))
  }

  @Test
  fun `authenticated-paths require a principal even under the permit-all default policy`() {
    val interceptor =
      interceptor(AuthorizationProperties(authenticatedPaths = listOf("/api/widgets")))

    assertThrows(UnauthorizedException::class.java) {
      interceptor.preHandle(request, response, handlerFor("unannotated"))
    }
  }

  @Test
  fun `non-HandlerMethod handlers are always allowed through`() {
    val interceptor = interceptor(AuthorizationProperties(defaultPolicy = DefaultPolicy.DENY_ALL))

    assertTrue(interceptor.preHandle(request, response, Any()))
  }

  private fun interceptor(properties: AuthorizationProperties) =
    AuthorizationInterceptor(
      accessor,
      properties,
    )

  private fun handlerFor(methodName: String): HandlerMethod {
    val controller = FakeController()
    val method = FakeController::class.java.getDeclaredMethod(methodName)
    return HandlerMethod(controller, method)
  }
}
