package dev.parcelview.auth.user

import dev.parcelview.auth.AuthException
import dev.parcelview.auth.token.RefreshTokenRepository
import java.util.UUID
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class UserService(
    private val users: AppUserRepository,
    private val identities: UserIdentityRepository,
    private val refreshTokens: RefreshTokenRepository,
    private val events: ApplicationEventPublisher,
) {
    @Transactional
    fun delete(userId: UUID) {
        if (!users.existsById(userId)) {
            throw AuthException.UserNotFound()
        }
        refreshTokens.deleteAllByUserId(userId)
        identities.deleteAllByUserId(userId)
        users.deleteById(userId)
        events.publishEvent(UserDeletedEvent(userId))
    }
}
