package dev.parcelview.auth.token

import dev.parcelview.auth.AuthException
import dev.parcelview.auth.AuthProperties
import dev.parcelview.auth.user.AppUser
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.toJavaInstant
import org.springframework.stereotype.Service

class RotatedRefreshToken(val user: AppUser, val refreshToken: String)

@Service
class RefreshTokenService(
    private val repository: RefreshTokenRepository,
    private val properties: AuthProperties,
    private val clock: Clock = Clock.System,
) {
    private val random = SecureRandom()

    fun issue(user: AppUser, familyId: UUID = UUID.randomUUID()): String {
        val raw = ByteArray(32).also(random::nextBytes).let(Base64.getUrlEncoder().withoutPadding()::encodeToString)
        repository.save(
            RefreshToken(
                user = user,
                tokenHash = hash(raw),
                familyId = familyId,
                expiresAt = now().plus(properties.refreshTokenTtl),
            ),
        )
        return raw
    }

    fun rotate(raw: String): RotatedRefreshToken {
        val token = repository.findByTokenHash(hash(raw)) ?: throw AuthException.InvalidRefreshToken()
        val now = now()

        if (token.revokedAt != null) {
            repository.revokeFamily(token.familyId, now)
            throw AuthException.InvalidRefreshToken()
        }
        if (!token.expiresAt.isAfter(now)) {
            throw AuthException.InvalidRefreshToken()
        }

        token.revokedAt = now
        return RotatedRefreshToken(token.user, issue(token.user, token.familyId))
    }

    fun revoke(raw: String) {
        val token = repository.findByTokenHash(hash(raw)) ?: return
        repository.revokeFamily(token.familyId, now())
    }

    private fun now() = clock.now().toJavaInstant()

    private fun hash(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }
}
