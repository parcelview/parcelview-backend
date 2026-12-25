package dev.parcelview.auth

import kotlinx.serialization.Serializable

@Serializable
class CredentialsRequest(val email: String, val password: String)

@Serializable
class RefreshRequest(val refreshToken: String)

@Serializable
class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val tokenType: String = "Bearer",
)

@Serializable
data class MeResponse(val id: String, val email: String)
