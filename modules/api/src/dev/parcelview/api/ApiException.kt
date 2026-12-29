package dev.parcelview.api

import org.springframework.http.HttpStatus

abstract class ApiException(
    val code: String,
    val status: HttpStatus,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
