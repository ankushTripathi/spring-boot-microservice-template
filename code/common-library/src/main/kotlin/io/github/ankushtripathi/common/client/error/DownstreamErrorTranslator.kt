package io.github.ankushtripathi.common.client.error

import org.springframework.http.HttpRequest
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.client.ClientHttpResponse
import org.springframework.web.client.HttpClientErrorException
import org.springframework.web.client.HttpServerErrorException
import org.springframework.web.client.HttpStatusCodeException
import org.springframework.web.client.RestClient
import com.fasterxml.jackson.databind.ObjectMapper

import io.github.ankushtripathi.common.exception.BaseApplicationException
import io.github.ankushtripathi.common.exception.ClientException
import io.github.ankushtripathi.common.exception.ConflictException
import io.github.ankushtripathi.common.exception.ForbiddenException
import io.github.ankushtripathi.common.exception.ResourceNotFoundException
import io.github.ankushtripathi.common.exception.ServerException
import io.github.ankushtripathi.common.exception.UnauthorizedException
import io.github.ankushtripathi.common.exception.code.ErrorCode
import io.github.ankushtripathi.common.exception.model.ErrorResponse

/**
 * Translates a downstream service's [ErrorResponse] body back into this repo's own exception
 * hierarchy, keyed off HTTP status (not the peer's raw `errorCode`, which isn't guaranteed to
 * share this service's bit layout - see [io.github.ankushtripathi.common.exception.code.BaseErrorCode]).
 * Without this, a chain of internal calls would lose the peer's structured error at every hop,
 * surfacing only a generic [HttpClientErrorException]/[HttpServerErrorException].
 *
 * Falls back to reconstructing Spring's own default exception when the body isn't a parseable
 * [ErrorResponse] - e.g. the peer is a non-common-library-based API - so behavior for truly
 * external calls is unchanged from `RestClient`'s default.
 */
class DownstreamErrorTranslator(
  private val objectMapper: ObjectMapper,
) : RestClient.ResponseSpec.ErrorHandler {
  override fun handle(
    request: HttpRequest,
    response: ClientHttpResponse,
  ) {
    val bodyBytes = response.body.readBytes()
    val errorResponse = parseErrorResponse(bodyBytes)
    throw errorResponse?.let {
      translate(response.statusCode, it)
    } ?: fallbackException(response, bodyBytes)
  }

  private fun parseErrorResponse(bodyBytes: ByteArray): ErrorResponse? =
    runCatching { objectMapper.readValue(bodyBytes, ErrorResponse::class.java) }.getOrNull()

  private fun translate(
    statusCode: HttpStatusCode,
    errorResponse: ErrorResponse,
  ): BaseApplicationException {
    val errorCode: ErrorCode = PeerErrorCode(errorResponse.errorCode, errorResponse.message)
    return when (HttpStatus.resolve(statusCode.value())) {
      HttpStatus.NOT_FOUND -> ResourceNotFoundException(errorCode, errorResponse.message)
      HttpStatus.UNAUTHORIZED -> UnauthorizedException(errorCode, errorResponse.message)
      HttpStatus.FORBIDDEN -> ForbiddenException(errorCode, errorResponse.message)
      HttpStatus.CONFLICT ->
        ConflictException(
          errorCode,
          errorResponse.message,
          details = errorResponse.details,
        )
      else ->
        if (statusCode.is5xxServerError) {
          ServerException(errorCode, errorResponse.message, details = errorResponse.details)
        } else {
          ClientException(errorCode, errorResponse.message, details = errorResponse.details)
        }
    }
  }

  private fun fallbackException(
    response: ClientHttpResponse,
    bodyBytes: ByteArray,
  ): HttpStatusCodeException {
    val statusCode = response.statusCode
    return if (statusCode.is5xxServerError) {
      HttpServerErrorException.create(
        statusCode,
        response.statusText,
        response.headers,
        bodyBytes,
        null,
      )
    } else {
      HttpClientErrorException.create(
        statusCode,
        response.statusText,
        response.headers,
        bodyBytes,
        null,
      )
    }
  }

  private class PeerErrorCode(private val code: Int, private val peerMessage: String) : ErrorCode {
    override fun getCode(): Int = code

    override fun getMessage(): String = peerMessage
  }
}
