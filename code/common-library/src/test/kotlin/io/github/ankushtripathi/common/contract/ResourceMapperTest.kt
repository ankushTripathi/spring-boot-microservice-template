package io.github.ankushtripathi.common.contract

import java.time.Instant
import java.util.UUID

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest

import io.github.ankushtripathi.common.persistence.AuditableEntity

private class TestEntity(val name: String) : AuditableEntity()

private class MapperTestResponse(
  id: UUID,
  createdAt: Instant,
  updatedAt: Instant,
  updatedBy: String?,
) : BaseResponse(id, createdAt, updatedAt, updatedBy)

private class TestMapper : ResourceMapper<String, TestEntity, String, MapperTestResponse>() {
  override fun toEntity(domain: String): TestEntity = TestEntity(domain)

  override fun toDomain(entity: TestEntity): String = entity.name

  override fun toDomain(request: String): String = request

  override fun toResponse(entity: TestEntity): MapperTestResponse =
    MapperTestResponse(
      id = requireNotNull(entity.id),
      createdAt = requireNotNull(entity.createdAt),
      updatedAt = requireNotNull(entity.updatedAt),
      updatedBy = entity.updatedBy,
    )
}

class ResourceMapperTest {
  @Test
  fun `toPagedResponse delegates to toResponse for each element`() {
    val entity =
      TestEntity("alice").apply {
        id = UUID.randomUUID()
        createdAt = Instant.EPOCH
        updatedAt = Instant.EPOCH
        updatedBy = "alice"
      }
    val page = PageImpl(listOf(entity), PageRequest.of(0, 10), 1)
    val mapper = TestMapper()

    val result = mapper.toPagedResponse(page)

    assertEquals(1, result.content.size)
    assertEquals(entity.id, result.content.single().id)
    assertEquals("alice", result.content.single().updatedBy)
  }
}
