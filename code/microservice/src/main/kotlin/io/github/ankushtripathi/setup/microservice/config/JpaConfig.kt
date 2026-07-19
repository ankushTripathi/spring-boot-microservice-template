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

package io.github.ankushtripathi.setup.microservice.config

import java.util.Optional

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.domain.AuditorAware
import org.springframework.data.jpa.repository.config.EnableJpaAuditing

import io.github.ankushtripathi.common.security.CurrentPrincipalAccessor

/**
 * Enables Spring Data JPA auditing for every [io.github.ankushtripathi.common.persistence.AuditableEntity]
 * and supplies the auditor identity written to its updBy column.
 *
 * @author ankushTripathi
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
class JpaConfig {
  // "system" is the fallback for requests with no resolved principal (internal jobs,
  // unauthenticated calls) - that's expected, not a placeholder for missing wiring.
  @Bean
  fun auditorAware(accessor: CurrentPrincipalAccessor): AuditorAware<String> =
    AuditorAware { Optional.of(accessor.current()?.subject ?: "system") }
}
