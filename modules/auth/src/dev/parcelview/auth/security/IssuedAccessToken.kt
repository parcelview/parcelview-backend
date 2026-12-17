package dev.parcelview.auth.security

data class IssuedAccessToken(val value: String, val expiresInSeconds: Long)
