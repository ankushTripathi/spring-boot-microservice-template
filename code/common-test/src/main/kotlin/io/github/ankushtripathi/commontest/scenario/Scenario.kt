package io.github.ankushtripathi.commontest.scenario

import org.slf4j.LoggerFactory

import io.github.ankushtripathi.commontest.rest.RestApiTestDsl

private val logger = LoggerFactory.getLogger(Scenario::class.java)

/**
 * A given/when/then narrative wrapper around [RestApiTestDsl] (exposed as [api]) - it doesn't
 * duplicate the DSL's request-building or assertion capabilities, just threads state between
 * steps (via [capture]/[recall]) and logs each step's description for failure context.
 * Assertions inside a `then` step stay plain AssertJ against the [io.github.ankushtripathi.commontest.rest.ApiResponse]
 * returned from calls made via [api].
 */
class Scenario internal constructor(val api: RestApiTestDsl) {
  private val captured = mutableMapOf<String, Any?>()

  fun given(
    description: String,
    block: Scenario.() -> Unit,
  ): Scenario = step(description, block)

  fun whenCalling(
    description: String,
    block: Scenario.() -> Unit,
  ): Scenario =
    step(
      description,
      block,
    )

  fun then(
    description: String,
    block: Scenario.() -> Unit,
  ): Scenario = step(description, block)

  fun capture(
    key: String,
    value: Any?,
  ) {
    captured[key] = value
  }

  @Suppress("UNCHECKED_CAST")
  fun <T> recall(key: String): T {
    val value = captured[key] ?: error("Scenario: nothing captured under '$key'")
    return value as T
  }

  private fun step(
    description: String,
    block: Scenario.() -> Unit,
  ): Scenario =
    apply {
      logger.info("Scenario step: {}", description)
      block()
    }
}

/**
 * Entry point for a [Scenario] against [restApi].
 */
fun scenario(
  restApi: RestApiTestDsl,
  block: Scenario.() -> Unit,
): Scenario = Scenario(restApi).apply(block)
