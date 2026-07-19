package io.github.ankushtripathi.common.exception.code

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ErrorCodeTest {
  private class TestErrorCode(private val code: Int) : ErrorCode {
    override fun getCode(): Int = code

    override fun getMessage(): String = "test"
  }

  @Test
  fun `default getHexCode formats as uppercase hex with 0x prefix`() {
    val errorCode = TestErrorCode(0x0102003)

    assertEquals("0x102003", errorCode.getHexCode())
  }

  @Test
  fun `default getHexCode uppercases hex letters`() {
    val errorCode = TestErrorCode(0x0FABCDE)

    assertEquals("0xFABCDE", errorCode.getHexCode())
  }
}
