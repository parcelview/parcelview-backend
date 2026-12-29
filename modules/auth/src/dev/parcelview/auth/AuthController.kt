package dev.parcelview.auth

import dev.parcelview.auth.data.CredentialsRequest
import dev.parcelview.auth.data.RefreshRequest
import dev.parcelview.auth.data.TokenResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/v1/auth", produces = ["application/json"])
@Tag(name = "Auth", description = "Account registration and sign-in")
class AuthController(
    private val authService: AuthService,
) {
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an account and sign in")
    fun register(@RequestBody body: CredentialsRequest): TokenResponse =
        authService.register(body.email, body.password)

    @PostMapping("/login")
    @Operation(summary = "Sign in with email and password")
    fun login(@RequestBody body: CredentialsRequest): TokenResponse =
        authService.login(body.email, body.password)

    @PostMapping("/refresh")
    @Operation(summary = "Exchange a refresh token for a new access + refresh token pair")
    fun refresh(@RequestBody body: RefreshRequest): TokenResponse =
        authService.refresh(body.refreshToken)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Revoke a refresh token (and every token rotated from it)")
    fun logout(@RequestBody body: RefreshRequest) =
        authService.logout(body.refreshToken)
}
