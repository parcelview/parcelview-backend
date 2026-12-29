package dev.parcelview.auth

import dev.parcelview.auth.data.TokenResponse
import dev.parcelview.auth.security.TokenService
import dev.parcelview.auth.token.RefreshTokenService
import dev.parcelview.auth.user.AppUser
import dev.parcelview.auth.user.AppUserRepository
import dev.parcelview.auth.user.UserIdentity
import dev.parcelview.auth.user.UserIdentityRepository
import java.util.UUID
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuthService(
    private val users: AppUserRepository,
    private val identities: UserIdentityRepository,
    private val refreshTokens: RefreshTokenService,
    private val accessTokens: TokenService,
    private val passwordEncoder: PasswordEncoder,
) {
    private val dummyHash by lazy { passwordEncoder.encode("dummy password for timing") }

    @Transactional
    fun register(email: String, password: String): TokenResponse {
        val normalised = AppUser.normaliseEmail(email)
        validateRegistration(normalised, password)
        if (users.existsByEmail(normalised)) {
            throw AuthException.EmailAlreadyRegistered()
        }

        val user = try {
            users.saveAndFlush(AppUser(email = normalised))
        } catch (_: DataIntegrityViolationException) {
            throw AuthException.EmailAlreadyRegistered()
        }
        identities.save(
            UserIdentity(
                user = user,
                provider = UserIdentity.LOCAL,
                subject = user.id.toString(),
                passwordHash = passwordEncoder.encode(password),
            ),
        )
        return issueTokens(user)
    }

    @Transactional
    fun login(email: String, password: String): TokenResponse {
        if (password.length > MAX_PASSWORD_LENGTH) {
            throw AuthException.InvalidCredentials()
        }
        val user = users.findByEmail(AppUser.normaliseEmail(email))
        val hash = user?.let { identities.findByProviderAndSubject(UserIdentity.LOCAL, it.id.toString())?.passwordHash }

        val passwordMatches = passwordEncoder.matches(password, hash ?: dummyHash)
        if (user == null || hash == null || !passwordMatches) {
            throw AuthException.InvalidCredentials()
        }
        return issueTokens(user)
    }

    @Transactional(noRollbackFor = [AuthException::class])
    fun refresh(refreshToken: String): TokenResponse {
        val rotated = refreshTokens.rotate(refreshToken)
        val access = accessTokens.issueAccessToken(rotated.user.savedId())
        return TokenResponse(access.value, rotated.refreshToken, access.expiresInSeconds)
    }

    @Transactional
    fun logout(refreshToken: String) {
        refreshTokens.revoke(refreshToken)
    }

    private fun issueTokens(user: AppUser): TokenResponse {
        val access = accessTokens.issueAccessToken(user.savedId())
        return TokenResponse(access.value, refreshTokens.issue(user), access.expiresInSeconds)
    }

    private fun AppUser.savedId(): UUID =
        id ?: throw IllegalStateException("User has no id: it must be saved before tokens are issued")

    private fun validateRegistration(email: String, password: String) {
        if (email.length > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matches(email)) {
            throw AuthException.InvalidRegistration("Email address is not valid")
        }
        if (password.length !in MIN_PASSWORD_LENGTH..MAX_PASSWORD_LENGTH) {
            throw AuthException.InvalidRegistration(
                "Password must be between $MIN_PASSWORD_LENGTH and $MAX_PASSWORD_LENGTH characters",
            )
        }
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 12
        const val MAX_PASSWORD_LENGTH = 128
        private const val MAX_EMAIL_LENGTH = 254
        private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
