package dev.parcelview.auth

import dev.parcelview.api.ApiException
import org.springframework.http.HttpStatus

sealed class AuthException(code: String, status: HttpStatus, message: String) : ApiException(code, status, message) {

    class InvalidCredentials :
        AuthException("INVALID_CREDENTIALS", HttpStatus.UNAUTHORIZED, "Invalid email or password")

    class InvalidRefreshToken :
        AuthException("INVALID_REFRESH_TOKEN", HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token")

    class EmailAlreadyRegistered :
        AuthException("EMAIL_ALREADY_REGISTERED", HttpStatus.CONFLICT, "An account with this email already exists")

    class InvalidRegistration(message: String) :
        AuthException("INVALID_REGISTRATION", HttpStatus.BAD_REQUEST, message)

    /** The token is valid but its user no longer exists (e.g. deleted): the client should sign out. */
    class UserNotFound :
        AuthException(AUTH_REQUIRED, HttpStatus.UNAUTHORIZED, "Authentication required")

    companion object {
        const val AUTH_REQUIRED = "AUTH_REQUIRED"
        const val ACCESS_DENIED = "ACCESS_DENIED"
    }
}
