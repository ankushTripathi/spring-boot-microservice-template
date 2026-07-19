package io.github.ankushtripathi.common.security.jwt

import java.util.Base64

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

private const val ROLES_CLAIM = "roles"

class GatewayTrustedJwtVerifierTest {
  private val verifier = GatewayTrustedJwtVerifier(ROLES_CLAIM)

  @Test
  fun `resolves a principal from an unverified token, same as UnverifiedJwtClaimsExtractor`() {
    val token = jwtOf("""{"sub":"alice","roles":["admin"]}""")

    val principal = verifier.verify("Bearer $token")

    assertEquals("alice", principal?.subject)
    assertEquals(setOf("admin"), principal?.roles)
  }

  @Test
  fun `returns null for a null header`() {
    assertNull(verifier.verify(null))
  }

  private fun jwtOf(payloadJson: String): String {
    val header = encodeSegment("""{"alg":"none"}""")
    val payload = encodeSegment(payloadJson)
    return "$header.$payload.sig"
  }

  private fun encodeSegment(json: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())
}
