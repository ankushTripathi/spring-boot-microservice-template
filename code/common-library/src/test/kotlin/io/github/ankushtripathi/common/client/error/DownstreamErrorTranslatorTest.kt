package io.github.ankushtripathi.common.client.error

import java.io.ByteArrayInputStream

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpRequest
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.client.ClientHttpResponse
import org.springframework.web.client.HttpServerErrorException
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper

import io.github.ankushtripathi.common.exception.ClientException
import io.github.ankushtripathi.common.exception.ConflictException
import io.github.ankushtripathi.common.exception.ForbiddenException
import io.github.ankushtripathi.common.exception.ResourceNotFoundException
import io.github.ankushtripathi.common.exception.ServerException
import io.github.ankushtripathi.common.exception.UnauthorizedException
import io.mockk.every
import io.mockk.mockk

class DownstreamErrorTranslatorTest {
  private val objectMapper: ObjectMapper = jacksonObjectMapper().registerModule(JavaTimeModule())
  private val translator = DownstreamErrorTranslator(objectMapper)

  private fun errorResponseBody(): ByteArray =
    """
    {"errorCode":123,"errorCodeHex":"0x7B","message":"peer message","path":"/x",
    "timestamp":"2024-01-01T00:00:00Z","details":null}
    """.trimIndent().toByteArray()

  private fun mockResponse(
    statusCode: HttpStatusCode,
    body: ByteArray,
    statusText: String = "",
  ): ClientHttpResponse {
    val response = mockk<ClientHttpResponse>()
    every { response.statusCode } returns statusCode
    every { response.body } returns ByteArrayInputStream(body)
    every { response.statusText } returns statusText
    every { response.headers } returns HttpHeaders()
    return response
  }

  private val request: HttpRequest = mockk()

  @Test
  fun `maps 404 to ResourceNotFoundException carrying the peer's message and code`() {
    val ex =
      assertThrows(ResourceNotFoundException::class.java) {
        translator.handle(request, mockResponse(HttpStatus.NOT_FOUND, errorResponseBody()))
      }
    assertEquals("peer message", ex.message)
    assertEquals(123, ex.getCode())
  }

  @Test
  fun `maps 401 to UnauthorizedException`() {
    assertThrows(UnauthorizedException::class.java) {
      translator.handle(request, mockResponse(HttpStatus.UNAUTHORIZED, errorResponseBody()))
    }
  }

  @Test
  fun `maps 403 to ForbiddenException`() {
    assertThrows(ForbiddenException::class.java) {
      translator.handle(request, mockResponse(HttpStatus.FORBIDDEN, errorResponseBody()))
    }
  }

  @Test
  fun `maps 409 to ConflictException`() {
    assertThrows(ConflictException::class.java) {
      translator.handle(request, mockResponse(HttpStatus.CONFLICT, errorResponseBody()))
    }
  }

  @Test
  fun `maps other 4xx to ClientException`() {
    assertThrows(ClientException::class.java) {
      translator.handle(request, mockResponse(HttpStatus.BAD_REQUEST, errorResponseBody()))
    }
  }

  @Test
  fun `maps 5xx to ServerException`() {
    assertThrows(ServerException::class.java) {
      translator.handle(
        request,
        mockResponse(HttpStatus.INTERNAL_SERVER_ERROR, errorResponseBody()),
      )
    }
  }

  @Test
  fun `falls back to Spring's own exception when the body is not a parseable ErrorResponse`() {
    val response =
      mockResponse(HttpStatus.BAD_GATEWAY, "not json".toByteArray(), statusText = "Bad Gateway")

    assertThrows(HttpServerErrorException::class.java) {
      translator.handle(request, response)
    }
  }
}
