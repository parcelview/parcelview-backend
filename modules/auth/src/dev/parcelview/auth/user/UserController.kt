package dev.parcelview.auth.user

import dev.parcelview.auth.AuthException
import dev.parcelview.auth.MeResponse
import dev.parcelview.auth.security.userId
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Auth")
class UserController(
    private val users: AppUserRepository,
) {
    @GetMapping("/v1/me", produces = ["application/json"])
    @Operation(summary = "The signed-in user")
    fun me(@AuthenticationPrincipal jwt: Jwt): MeResponse {
        val user = users.findById(jwt.userId()).orElseThrow { AuthException.UserNotFound() }
        return MeResponse(id = jwt.userId().toString(), email = user.email)
    }
}
