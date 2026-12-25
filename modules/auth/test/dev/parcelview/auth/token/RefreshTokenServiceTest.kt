package dev.parcelview.auth.token

import com.google.common.truth.Truth.assertThat
import dev.parcelview.auth.AuthException
import dev.parcelview.auth.AuthProperties
import dev.parcelview.auth.user.AppUser
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.util.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant

class RefreshTokenServiceTest {

    private val now = Instant.parse("2026-12-17T12:00:00Z")
    private val clock = object : Clock {
        override fun now() = this@RefreshTokenServiceTest.now
    }
    private val user = AppUser(id = UUID.randomUUID(), email = "a@b.co")
    private val repository = mockk<RefreshTokenRepository>(relaxed = true)
    private val saved = mutableListOf<RefreshToken>()
    private val service = RefreshTokenService(
        repository,
        AuthProperties(issuer = "https://test/api", refreshTokenTtl = Duration.ofDays(30)),
        clock,
    )

    init {
        every { repository.save(capture(saved)) } answers { firstArg() }
    }

    private fun issueAndCapture(familyId: UUID = UUID.randomUUID()): Pair<String, RefreshToken> {
        val raw = service.issue(user, familyId)
        val token = saved.last()
        every { repository.findByTokenHash(token.tokenHash) } returns token
        return raw to token
    }

    @Nested
    inner class Issue {
        @Test
        fun `stores only a hash of the token, never the token itself`() {
            val [raw, stored] = issueAndCapture()

            assertThat(stored.tokenHash).isNotEqualTo(raw)
            assertThat(stored.tokenHash).doesNotContain(raw)
        }

        @Test
        fun `tokens are random and expire after the configured ttl`() {
            val [first, stored] = issueAndCapture()
            val [second, _] = issueAndCapture()

            assertThat(first).isNotEqualTo(second)
            assertThat(stored.expiresAt).isEqualTo(now.toJavaInstant().plus(Duration.ofDays(30)))
        }
    }

    @Nested
    inner class Rotate {
        @Test
        fun `revokes the used token and issues a new one in the same family`() {
            val [raw, old] = issueAndCapture()

            val rotated = service.rotate(raw)

            assertThat(old.revokedAt).isNotNull()
            assertThat(rotated.refreshToken).isNotEqualTo(raw)
            assertThat(saved.last().familyId).isEqualTo(old.familyId)
            assertThat(rotated.user).isSameInstanceAs(user)
        }

        @Test
        fun `reusing a revoked token revokes the whole family`() {
            val [raw, old] = issueAndCapture()
            service.rotate(raw)

            assertThrows<AuthException.InvalidRefreshToken> { service.rotate(raw) }

            verify { repository.revokeFamily(old.familyId, any()) }
        }

        @Test
        fun `expired token is rejected`() {
            val [raw, old] = issueAndCapture()
            val familyId = old.familyId
            every { repository.findByTokenHash(old.tokenHash) } returns RefreshToken(
                user = user,
                tokenHash = old.tokenHash,
                familyId = familyId,
                expiresAt = now.toJavaInstant().minusSeconds(1),
            )

            assertThrows<AuthException.InvalidRefreshToken> { service.rotate(raw) }
        }

        @Test
        fun `unknown token is rejected`() {
            every { repository.findByTokenHash(any()) } returns null

            assertThrows<AuthException.InvalidRefreshToken> { service.rotate("made-up") }
        }
    }

    @Test
    fun `revoke revokes the family and ignores unknown tokens`() {
        val [raw, token] = issueAndCapture()
        service.revoke(raw)
        verify { repository.revokeFamily(token.familyId, any()) }

        every { repository.findByTokenHash(any()) } returns null
        service.revoke("made-up")
    }
}
