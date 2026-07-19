package io.github.ankushtripathi.common.security.filter

import java.util.Base64

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.slf4j.MDC
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

import io.github.ankushtripathi.common.security.context.SecurityContextMdcKeys
import io.github.ankushtripathi.common.security.context.ThreadLocalCurrentPrincipalAccessor
import io.github.ankushtripathi.common.security.jwt.GatewayTrustedJwtVerifier
import jakarta.servlet.FilterChain

private const val ROLES_CLAIM = "roles"

class SecurityContextFilterTest {
  private val accessor = ThreadLocalCurrentPrincipalAccessor()
  private val filter = SecurityContextFilter(accessor, GatewayTrustedJwtVerifier(ROLES_CLAIM))

  @Test
  fun `resolves the principal and MDC key during the chain, then clears both`() {
    val request = MockHttpServletRequest("GET", "/api/things")
    request.addHeader("Authorization", "Bearer ${jwtOf("""{"sub":"alice"}""")}")
    val response = MockHttpServletResponse()
    var subjectDuringChain: String? = null
    var mdcDuringChain: String? = null
    val chain =
      FilterChain { _, _ ->
        subjectDuringChain = accessor.current()?.subject
        mdcDuringChain = MDC.get(SecurityContextMdcKeys.PRINCIPAL_SUBJECT)
      }

    filter.doFilter(request, response, chain)

    assertEquals("alice", subjectDuringChain)
    assertEquals("alice", mdcDuringChain)
    assertNull(accessor.current())
    assertNull(MDC.get(SecurityContextMdcKeys.PRINCIPAL_SUBJECT))
  }

  @Test
  fun `proceeds with no principal and no MDC key when there is no Authorization header`() {
    val request = MockHttpServletRequest("GET", "/api/things")
    val response = MockHttpServletResponse()
    var chainRan = false
    var subjectDuringChain: String? = null
    val chain =
      FilterChain { _, _ ->
        chainRan = true
        subjectDuringChain = accessor.current()?.subject
      }

    filter.doFilter(request, response, chain)

    assertEquals(true, chainRan)
    assertNull(subjectDuringChain)
    assertNull(MDC.get(SecurityContextMdcKeys.PRINCIPAL_SUBJECT))
  }

  @Test
  fun `clears the accessor even when the chain throws`() {
    val request = MockHttpServletRequest("GET", "/api/things")
    request.addHeader("Authorization", "Bearer ${jwtOf("""{"sub":"alice"}""")}")
    val response = MockHttpServletResponse()
    val chain = FilterChain { _, _ -> throw IllegalStateException("boom") }

    assertThrows(IllegalStateException::class.java) {
      filter.doFilter(request, response, chain)
    }

    assertNull(accessor.current())
    assertNull(MDC.get(SecurityContextMdcKeys.PRINCIPAL_SUBJECT))
  }

  private fun jwtOf(payloadJson: String): String {
    val header = encodeSegment("""{"alg":"none"}""")
    val payload = encodeSegment(payloadJson)
    return "$header.$payload.sig"
  }

  private fun encodeSegment(json: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())
}
