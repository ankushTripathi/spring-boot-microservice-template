package io.github.ankushtripathi.common.security.jwt

import java.util.Base64

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

private const val DEFAULT_ROLES_CLAIM = "roles"

class UnverifiedJwtClaimsExtractorTest {
  @Test
  fun `extracts subject and roles from a well-formed unverified token`() {
    val token = jwtOf("""{"sub":"alice","roles":["admin","user"]}""")

    val principal = UnverifiedJwtClaimsExtractor.extract("Bearer $token", DEFAULT_ROLES_CLAIM)

    assertEquals("alice", principal?.subject)
    assertEquals(setOf("admin", "user"), principal?.roles)
    assertEquals(token, principal?.rawToken)
  }

  @Test
  fun `is case-insensitive on the Bearer scheme`() {
    val token = jwtOf("""{"sub":"alice"}""")

    val principal = UnverifiedJwtClaimsExtractor.extract("bearer $token", DEFAULT_ROLES_CLAIM)

    assertEquals("alice", principal?.subject)
  }

  @Test
  fun `defaults roles to empty set when the claim is absent`() {
    val token = jwtOf("""{"sub":"alice"}""")

    val principal = UnverifiedJwtClaimsExtractor.extract("Bearer $token", DEFAULT_ROLES_CLAIM)

    assertEquals(emptySet<String>(), principal?.roles)
  }

  @Test
  fun `defaults roles to empty set when the claim is not a list`() {
    val token = jwtOf("""{"sub":"alice","roles":"admin"}""")

    val principal = UnverifiedJwtClaimsExtractor.extract("Bearer $token", DEFAULT_ROLES_CLAIM)

    assertEquals(emptySet<String>(), principal?.roles)
  }

  @Test
  fun `reads roles from a custom-configured claim name`() {
    val token = jwtOf("""{"sub":"alice","scope":["read"]}""")

    val principal = UnverifiedJwtClaimsExtractor.extract("Bearer $token", "scope")

    assertEquals(setOf("read"), principal?.roles)
  }

  @Test
  fun `returns null for a null header`() {
    assertNull(UnverifiedJwtClaimsExtractor.extract(null, DEFAULT_ROLES_CLAIM))
  }

  @Test
  fun `returns null for a non-Bearer scheme`() {
    assertNull(UnverifiedJwtClaimsExtractor.extract("Basic dXNlcjpwYXNz", DEFAULT_ROLES_CLAIM))
  }

  @Test
  fun `returns null when the token does not have exactly three segments`() {
    assertNull(UnverifiedJwtClaimsExtractor.extract("Bearer only.two", DEFAULT_ROLES_CLAIM))
  }

  @Test
  fun `returns null for a payload segment that is not valid base64`() {
    assertNull(
      UnverifiedJwtClaimsExtractor.extract(
        "Bearer header.!!!not-base64!!!.sig",
        DEFAULT_ROLES_CLAIM,
      ),
    )
  }

  @Test
  fun `returns null for a payload segment that decodes but is not valid JSON`() {
    val notJson =
      Base64.getUrlEncoder().withoutPadding().encodeToString(
        "not json".toByteArray(),
      )

    assertNull(
      UnverifiedJwtClaimsExtractor.extract("Bearer header.$notJson.sig", DEFAULT_ROLES_CLAIM),
    )
  }

  @Test
  fun `returns null when the sub claim is missing`() {
    val token = jwtOf("""{"roles":["admin"]}""")

    assertNull(UnverifiedJwtClaimsExtractor.extract("Bearer $token", DEFAULT_ROLES_CLAIM))
  }

  private fun jwtOf(payloadJson: String): String {
    val header = encodeSegment("""{"alg":"none"}""")
    val payload = encodeSegment(payloadJson)
    return "$header.$payload.sig"
  }

  private fun encodeSegment(json: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray())
}
