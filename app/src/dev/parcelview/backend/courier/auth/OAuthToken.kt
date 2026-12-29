package dev.parcelview.backend.courier.auth

import java.time.Instant

data class OAuthToken(
    val accessToken: String,
    val expiresAt: Instant,
) {
    fun isExpired(bufferSeconds: Long = 30): Boolean =
        Instant.now() > expiresAt.minusSeconds(bufferSeconds)
}
