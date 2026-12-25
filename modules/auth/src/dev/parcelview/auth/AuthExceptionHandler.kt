package dev.parcelview.auth

import java.time.Instant
import kotlinx.serialization.Serializable
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler

@ControllerAdvice
class AuthExceptionHandler {

    @ExceptionHandler(AuthException::class)
    fun handle(ex: AuthException): ResponseEntity<AuthErrorResponse> {
        val status = when (ex) {
            is AuthException.InvalidCredentials -> HttpStatus.UNAUTHORIZED
            is AuthException.InvalidRefreshToken -> HttpStatus.UNAUTHORIZED
            is AuthException.UserNotFound -> HttpStatus.UNAUTHORIZED
            is AuthException.EmailAlreadyRegistered -> HttpStatus.CONFLICT
            is AuthException.InvalidRegistration -> HttpStatus.BAD_REQUEST
        }
        return ResponseEntity.status(status).body(AuthErrorResponse(ex.message))
    }
}

@Serializable
data class AuthErrorResponse(val message: String?, val timestamp: String = Instant.now().toString())
