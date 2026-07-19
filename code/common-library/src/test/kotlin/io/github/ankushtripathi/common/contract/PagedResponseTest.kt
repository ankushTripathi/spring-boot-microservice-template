package io.github.ankushtripathi.common.contract

import java.time.Instant
import java.util.UUID

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest

private class TestResponse(
  id: UUID,
  createdAt: Instant,
  updatedAt: Instant,
  updatedBy: String?,
) : BaseResponse(id, createdAt, updatedAt, updatedBy)

class PagedResponseTest {
  @Test
  fun `of maps page metadata and content via the given mapper`() {
    val page = PageImpl(listOf("a", "b"), PageRequest.of(1, 2), 10)

    val result =
      PagedResponse.of(page) { value ->
        TestResponse(UUID.randomUUID(), Instant.EPOCH, Instant.EPOCH, value)
      }

    assertEquals(listOf("a", "b"), result.content.map { it.updatedBy })
    assertEquals(1, result.page)
    assertEquals(2, result.size)
    assertEquals(10L, result.totalElements)
    assertEquals(5, result.totalPages)
    assertTrue(result.hasNext)
  }
}
