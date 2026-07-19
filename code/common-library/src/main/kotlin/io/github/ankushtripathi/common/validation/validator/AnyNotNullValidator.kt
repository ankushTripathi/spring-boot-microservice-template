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

package io.github.ankushtripathi.common.validation.validator

import kotlin.reflect.full.memberProperties

import io.github.ankushtripathi.common.validation.AnyNotNull
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext

/**
 * Validator for [AnyNotNull]
 *
 * @author ankushTripathi
 */
class AnyNotNullValidator : ConstraintValidator<AnyNotNull, Any> {
  private lateinit var fields: Array<String>

  override fun initialize(annotation: AnyNotNull) {
    this.fields = annotation.fields
  }

  override fun isValid(
    value: Any?,
    context: ConstraintValidatorContext,
  ): Boolean {
    if (value == null) return false

    val kClass = value::class
    val props = kClass.memberProperties.associateBy { it.name }

    return fields.any { field ->
      props[field]?.getter?.call(value).let {
        when (it) {
          is String -> it.isNotBlank()
          null -> false
          else -> true
        }
      }
    }
  }
}
