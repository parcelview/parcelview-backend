package dev.parcelview.api

import java.time.Instant

data class ApiError(
    val code: String,
    val message: String,
    val timestamp: Instant = Instant.now(),
)
