package dev.parcelview.auth

sealed class AuthException(message: String) : RuntimeException(message) {

    class InvalidCredentials : AuthException("Invalid email or password")

    class InvalidRefreshToken : AuthException("Invalid or expired refresh token")

    class EmailAlreadyRegistered : AuthException("An account with this email already exists")

    class InvalidRegistration(message: String) : AuthException(message)

    class UserNotFound : AuthException("Authentication required")
}
