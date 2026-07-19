---
name: scaffold-resource
description: Generate the Entity/Request/Response/Mapper quartet for a resource from its hand-written domain class and Flyway migration. Use when asked to scaffold, generate, or create a new resource/entity for the microservice (e.g. "scaffold User", "generate the Order resource").
---

# scaffold-resource

Usage: `/scaffold-resource <ResourceName> [--history]`

Generates `<ResourceName>Entity`, `<ResourceName>Request`, `<ResourceName>Response`, and
`<ResourceName>Mapper` from an already hand-written `microservice.domain.<ResourceName>` class
**and** an already hand-written Flyway migration that creates its table. Both must exist first
— follow these steps in order, and do not improvise extra steps or ask the user for a field
list; everything is derived from the domain class and the migration.

## Steps

1. **Find and parse the domain class.** Grep for `data class <ResourceName>(` under
   `microservice/src/main/kotlin/**/microservice/domain/`. Read the file and parse each
   primary-constructor property: name, type, nullability, default value.

2. **Verify the identity field.** The domain class must declare `val id: UUID? = null` exactly
   (nullable `UUID`, default `null`). If it's missing, wrong-typed, or non-nullable, stop and
   report the exact line to fix. Do not generate anything.

3. **Find and parse the Flyway migration.** `<table>` = `<ResourceName>` lowercased (snake_case
   singular, e.g. `User` → `user`). Search `microservice/src/main/resources/db/migration/*.sql`
   for a `CREATE TABLE ... <table>` statement. If none exists, stop and tell the user to write
   one first (suggest a filename: next unused `V<n>__create_<table>_table.sql`). Do not write
   or infer migration SQL yourself.

   From the matched `CREATE TABLE` (and any `ALTER TABLE ... ADD CONSTRAINT ... UNIQUE`/
   `PRIMARY KEY` statements against the same table), record per column: nullable?,
   `VARCHAR(n)`/`CHAR(n)` length if any, and whether it's UNIQUE.

4. **Cross-check schema against the domain class.** Five columns are reserved for
   `AuditableEntity` and are *not* domain fields — skip them in this check: `id`, `created_at`,
   `updated_at`, `updated_by`, `version`. For every other column/domain-field pair, matched by
   snake_case name:
   - Every remaining domain field must have a matching column, and every remaining column must
     have a matching domain field. Stop and name the exact mismatch if not — don't guess.
   - The column's nullability must agree with the field's Kotlin nullability (`NOT NULL` ⇔
     non-nullable type). Stop and name the exact mismatch if not.

5. **Refuse if any target file already exists.** Check for all four below. If any exist, stop
   immediately and report which ones — never overwrite a hand-edited file.
   - `microservice/src/main/kotlin/**/microservice/entity/<ResourceName>Entity.kt`
   - `microservice/src/main/kotlin/**/microservice/mapper/<ResourceName>Mapper.kt`
   - `common-library/src/main/kotlin/**/common/contract/<resource>/<ResourceName>Request.kt`
   - `common-library/src/main/kotlin/**/common/contract/<resource>/<ResourceName>Response.kt`

   (`<resource>` = `<ResourceName>` lowercased, e.g. `User` → `user`.)

6. **Generate the four files** using the templates below and these three rules:
   - **Copy rule** (used for every method body in the mapper): for a target field, if a source
     object has a property with the *exact same name and exact same type* (nullability
     included), emit a direct copy; otherwise emit `TODO("map manually")`. Never guess an
     unwrap, conversion, or default.
   - **Audit-unwrap rule** (used only in `toResponse`, which takes the *entity*, not the
     domain object — see the `ResourceMapper.toResponse(entity: E): Res` signature): `id`,
     `createdAt`, `updatedAt` are non-nullable on `Res` but nullable on `AuditableEntity`
     (unset until persisted), so emit `requireNotNull(entity.<field>) { "<EntityType>.<field>
     is null - was it persisted?" }` for each rather than a bare `TODO`. `updatedBy` is
     nullable on both sides (same name, same type) — copy rule applies, direct copy.
   - **Schema-inference rule** (used only for `<ResourceName>Entity` and `<ResourceName>Request`,
     mechanical only — never guess a semantic/format validator from a column name):
     - `NOT NULL` column → entity: `@Column(nullable = false, ...)`. Request: add
       `@field:NotBlank(groups = [OnCreateValidationGroup::class])` for `String`/`String?`
       fields, or `@field:NotNull(groups = [OnCreateValidationGroup::class])` for every other
       type.
     - `VARCHAR(n)`/`CHAR(n)` column → entity: `@Column(length = n, ...)`. Request: add
       `@field:Size(max = n)` (no `groups`).
     - `UNIQUE` column → entity only: `@Column(unique = true, ...)`. Never add a uniqueness
       validator to the Request — that stays a DB/service-layer concern.
     - Always keep the `// TODO: validation` marker on every Request field regardless of the
       above — it now specifically means "review for semantic/format rules (e.g. `@Email`,
       `@Past`, `@Pattern`, a custom validator) that the schema can't express."

7. **If `--history` was passed**, add `@Audited` (`org.hibernate.envers.Audited`) as a
   class-level annotation on `<ResourceName>Entity`, then tell the user: the Envers Gradle
   dependency and a `<table>_aud` / `revinfo` Flyway migration still need to be added by hand.
   Never edit `build.gradle.kts` or write migration SQL yourself, with or without `--history`.

## Templates

Package/path conventions:
- Entity: `microservice.entity`.
- Mapper: `microservice.mapper`.
- Request/Response: `common.contract.<resource>` in common-library.

### `<ResourceName>Entity.kt`

```kotlin
package io.github.ankushtripathi.setup.microservice.entity

import io.github.ankushtripathi.common.persistence.AuditableEntity
import jakarta.persistence.Entity
import jakarta.persistence.Table
// ...jakarta.persistence.Column only if a field needs nullable=false/length/unique, plus
// imports for each field's type

/**
 * JPA entity for [io.github.ankushtripathi.setup.microservice.domain.<ResourceName>].
 *
 * @author ankushTripathi
 */
@Entity
@Table(name = "<table>")
class <ResourceName>Entity(
    // one constructor property per non-id domain field, same name/type/nullability/default,
    // with @Column(nullable=..., length=..., unique=...) per the schema-inference rule
    var <field>: <Type> = <default>,
) : AuditableEntity()
```

`id`/`createdAt`/`updatedAt`/`updatedBy`/`version` come from `AuditableEntity` — never redeclare them.

### `<ResourceName>Request.kt`

Single DTO reused across create/update/delete/query (see
`common.validation.marker.ValidationGroupMarkers`). Mirror **every** domain field, including
`id`, verbatim (name/type/nullability/default unchanged), annotated per the schema-inference
rule:

```kotlin
package io.github.ankushtripathi.common.contract.<resource>

import io.github.ankushtripathi.common.validation.marker.OnCreateValidationGroup
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.util.UUID

/**
 * Inbound API request for <ResourceName>.
 *
 * @author ankushTripathi
 */
@Suppress("ForbiddenComment") // detekt's ForbiddenComment rule flags "TODO:" - these are intentional
data class <ResourceName>Request(
    // TODO: validation
    val id: UUID? = null,
    @field:NotBlank(groups = [OnCreateValidationGroup::class])
    @field:Size(max = 255)
    // TODO: validation
    val <field>: <Type>,
    // ...one property + its schema-derived annotations (if any) + one `// TODO: validation`
    // line per domain field
)
```

### `<ResourceName>Response.kt`

```kotlin
package io.github.ankushtripathi.common.contract.<resource>

import io.github.ankushtripathi.common.contract.BaseResponse

/**
 * Outbound API response for <ResourceName>.
 *
 * @author ankushTripathi
 */
data class <ResourceName>Response(
    override val id: UUID,
    override val createdAt: Instant,
    override val updatedAt: Instant,
    override val updatedBy: String?,
    // ...one property per domain field EXCEPT id, same name/type/nullability
) : BaseResponse(id, createdAt, updatedAt, updatedBy)
```

### `<ResourceName>Mapper.kt`

```kotlin
package io.github.ankushtripathi.setup.microservice.mapper

import io.github.ankushtripathi.common.contract.ResourceMapper
import io.github.ankushtripathi.common.contract.<resource>.<ResourceName>Request
import io.github.ankushtripathi.common.contract.<resource>.<ResourceName>Response
import io.github.ankushtripathi.setup.microservice.domain.<ResourceName>
import io.github.ankushtripathi.setup.microservice.entity.<ResourceName>Entity

/**
 * Maps [<ResourceName>] across its entity, request, and response shapes.
 *
 * @author ankushTripathi
 */
class <ResourceName>Mapper : ResourceMapper<<ResourceName>, <ResourceName>Entity, <ResourceName>Request, <ResourceName>Response>() {

    override fun toEntity(domain: <ResourceName>): <ResourceName>Entity =
        <ResourceName>Entity(
            // non-id fields: copy rule
        ).apply {
            id = domain.id // same name/type on both sides -> always a direct copy
        }

    override fun toDomain(entity: <ResourceName>Entity): <ResourceName> =
        <ResourceName>(
            id = entity.id,
            // remaining fields: copy rule
        )

    override fun toDomain(request: <ResourceName>Request): <ResourceName> =
        <ResourceName>(
            // request mirrors domain field-for-field (step 6), so this is normally all copies
        )

    override fun toResponse(entity: <ResourceName>Entity): <ResourceName>Response =
        <ResourceName>Response(
            id = requireNotNull(entity.id) { "<ResourceName>Entity.id is null - was it persisted?" },
            createdAt = requireNotNull(entity.createdAt) { "<ResourceName>Entity.createdAt is null - was it persisted?" },
            updatedAt = requireNotNull(entity.updatedAt) { "<ResourceName>Entity.updatedAt is null - was it persisted?" },
            updatedBy = entity.updatedBy, // same name/type on both sides -> always a direct copy
            // remaining fields: copy rule, sourced from entity (not domain)
        )
}
```

Apply the copy rule, audit-unwrap rule, and schema-inference rule literally for every `...` and
comment placeholder above — do not special-case individual resources.
