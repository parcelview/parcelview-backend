package dev.parcelview.api

import org.slf4j.LoggerFactory
import org.springframework.beans.TypeMismatchException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.HttpStatusCode
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.context.request.WebRequest
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.servlet.NoHandlerFoundException
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler
import org.springframework.web.servlet.resource.NoResourceFoundException

@RestControllerAdvice
class ApiExceptionHandler : ResponseEntityExceptionHandler() {

    private val log = LoggerFactory.getLogger(javaClass)

    @ExceptionHandler(ApiException::class)
    fun handleApiException(ex: ApiException): ResponseEntity<ApiError> =
        ResponseEntity.status(ex.status).body(ApiError(ex.code, ex.message ?: ex.status.reasonPhrase))

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception): ResponseEntity<ApiError> {
        log.error("Unhandled exception", ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiError(INTERNAL_ERROR, "Something went wrong"))
    }

    override fun handleExceptionInternal(
        ex: Exception,
        body: Any?,
        headers: HttpHeaders,
        statusCode: HttpStatusCode,
        request: WebRequest,
    ): ResponseEntity<Any>? {
        if (statusCode.is5xxServerError) {
            log.error("Request failed with {}", statusCode, ex)
        }
        return ResponseEntity.status(statusCode).headers(headers).body(toApiError(ex, statusCode))
    }

    private fun toApiError(ex: Exception, statusCode: HttpStatusCode): ApiError = when (ex) {
        is HttpMessageNotReadableException ->
            ApiError(MALFORMED_REQUEST, "Request body is missing or is not valid JSON")
        is MethodArgumentTypeMismatchException ->
            ApiError(INVALID_PARAMETER, "Parameter '${ex.name}' has an invalid value")
        is TypeMismatchException ->
            ApiError(INVALID_PARAMETER, "Parameter '${ex.propertyName}' has an invalid value")
        is MissingServletRequestParameterException ->
            ApiError(MISSING_PARAMETER, "Missing required parameter '${ex.parameterName}'")
        is NoResourceFoundException, is NoHandlerFoundException ->
            ApiError(NOT_FOUND, "No such endpoint")
        is HttpRequestMethodNotSupportedException ->
            ApiError(METHOD_NOT_ALLOWED, "Method ${ex.method} is not supported here")
        is HttpMediaTypeNotSupportedException ->
            ApiError(UNSUPPORTED_MEDIA_TYPE, "Content type ${ex.contentType} is not supported")
        else -> {
            val status = HttpStatus.resolve(statusCode.value())
            ApiError(status?.name ?: "ERROR", status?.reasonPhrase ?: "Request failed")
        }
    }

    companion object {
        const val MALFORMED_REQUEST = "MALFORMED_REQUEST"
        const val INVALID_PARAMETER = "INVALID_PARAMETER"
        const val MISSING_PARAMETER = "MISSING_PARAMETER"
        const val NOT_FOUND = "NOT_FOUND"
        const val METHOD_NOT_ALLOWED = "METHOD_NOT_ALLOWED"
        const val UNSUPPORTED_MEDIA_TYPE = "UNSUPPORTED_MEDIA_TYPE"
        const val INTERNAL_ERROR = "INTERNAL_ERROR"
    }
}
