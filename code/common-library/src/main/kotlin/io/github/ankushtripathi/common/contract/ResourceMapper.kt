/*
 * Copyright (c) 2026 Ankush Tripathi
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package io.github.ankushtripathi.common.contract

import org.springframework.data.domain.Page

import io.github.ankushtripathi.common.persistence.AuditableEntity

/**
 * Compile-time-enforced contract for translating a resource's domain object across its
 * persistence entity and API request/response shapes. Kept off the entity itself so
 * persistence stays decoupled from the API shape, and one entity isn't locked to one
 * response shape.
 *
 * @author ankushTripathi
 */
abstract class ResourceMapper<D, E : AuditableEntity, Req, Res : BaseResponse> {
  abstract fun toEntity(domain: D): E

  abstract fun toDomain(entity: E): D

  abstract fun toDomain(request: Req): D

  // Takes the entity, not the domain object: id/createdAt/updatedAt/updatedBy are audit
  // metadata AuditableEntity owns, and the domain object never carries them.
  abstract fun toResponse(entity: E): Res

  fun toPagedResponse(page: Page<E>): PagedResponse<Res> = PagedResponse.of(page, ::toResponse)
}
