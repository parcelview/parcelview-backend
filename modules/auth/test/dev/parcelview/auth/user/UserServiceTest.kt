package dev.parcelview.auth.user

import dev.parcelview.auth.AuthException
import dev.parcelview.auth.token.RefreshTokenRepository
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import io.mockk.verifyOrder
import java.util.UUID
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.context.ApplicationEventPublisher

class UserServiceTest {

    private val users = mockk<AppUserRepository>()
    private val identities = mockk<UserIdentityRepository>()
    private val refreshTokens = mockk<RefreshTokenRepository>()
    private val events = mockk<ApplicationEventPublisher>()
    private val service = UserService(users, identities, refreshTokens, events)

    private val userId = UUID.randomUUID()

    @Nested
    inner class Delete {
        @Test
        fun `deletes children before the user, then announces the deletion`() {
            every { users.existsById(userId) } returns true
            every { refreshTokens.deleteAllByUserId(userId) } returns 2
            every { identities.deleteAllByUserId(userId) } returns 1
            every { users.deleteById(userId) } just runs
            every { events.publishEvent(any<Any>()) } just runs

            service.delete(userId)

            verifyOrder {
                refreshTokens.deleteAllByUserId(userId)
                identities.deleteAllByUserId(userId)
                users.deleteById(userId)
                events.publishEvent(UserDeletedEvent(userId))
            }
        }

        @Test
        fun `an already-deleted user gets 401 and nothing is deleted or announced`() {
            every { users.existsById(userId) } returns false

            assertThrows<AuthException.UserNotFound> { service.delete(userId) }

            verify(exactly = 0) { refreshTokens.deleteAllByUserId(any()) }
            verify(exactly = 0) { users.deleteById(any()) }
            verify(exactly = 0) { events.publishEvent(any<Any>()) }
        }
    }
}
