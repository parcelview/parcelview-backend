package dev.parcelview.auth

import com.google.common.truth.Truth.assertThat
import dev.parcelview.auth.security.IssuedAccessToken
import dev.parcelview.auth.security.TokenService
import dev.parcelview.auth.token.RefreshTokenService
import dev.parcelview.auth.user.AppUser
import dev.parcelview.auth.user.AppUserRepository
import dev.parcelview.auth.user.UserIdentity
import dev.parcelview.auth.user.UserIdentityRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.password.PasswordEncoder
import java.util.*

class AuthServiceTest {

    private val users = mockk<AppUserRepository>()
    private val identities = mockk<UserIdentityRepository>()
    private val refreshTokens = mockk<RefreshTokenService>()
    private val accessTokens = mockk<TokenService>()
    private val passwordEncoder = mockk<PasswordEncoder>()
    private val service = AuthService(users, identities, refreshTokens, accessTokens, passwordEncoder)

    private val password = "password1234"
    private val user = AppUser(id = UUID.randomUUID(), email = "tester@test.dev")

    init {
        every { accessTokens.issueAccessToken(any()) } returns IssuedAccessToken("access", 900)
        every { refreshTokens.issue(any(), any()) } returns "refresh"
        every { passwordEncoder.encode(any()) } answers { "hashed:${firstArg<String>()}" }
        every { passwordEncoder.matches(any(), any()) } answers { secondArg<String?>() == "hashed:${firstArg<String>()}" }
    }

    @Nested
    inner class Register {
        @Test
        fun `normalises the email and stores a hashed local identity`() {
            val savedUser = slot<AppUser>()
            val savedIdentity = slot<UserIdentity>()
            every { users.existsByEmail(any()) } returns false
            every { users.saveAndFlush(capture(savedUser)) } returns user
            every { identities.save(capture(savedIdentity)) } answers { firstArg() }

            val response = service.register("  Tester@Test.DEV ", password)

            assertThat(savedUser.captured.email).isEqualTo("tester@test.dev")
            assertThat(savedIdentity.captured.provider).isEqualTo(UserIdentity.LOCAL)
            assertThat(savedIdentity.captured.subject).isEqualTo(user.id.toString())
            assertThat(savedIdentity.captured.passwordHash).isEqualTo("hashed:$password")
            assertThat(response.accessToken).isEqualTo("access")
            assertThat(response.refreshToken).isEqualTo("refresh")
        }

        @Test
        fun `rejects an email that is already registered`() {
            every { users.existsByEmail("tester@test.dev") } returns true

            assertThrows<AuthException.EmailAlreadyRegistered> { service.register("tester@test.dev", password) }
        }

        @Test
        fun `a concurrent duplicate caught by the unique constraint is still a conflict`() {
            every { users.existsByEmail(any()) } returns false
            every { users.saveAndFlush(any()) } throws DataIntegrityViolationException("duplicate key")

            assertThrows<AuthException.EmailAlreadyRegistered> { service.register("tester@test.dev", password) }
        }

        @Test
        fun `rejects invalid email and out-of-range passwords`() {
            assertThrows<AuthException.InvalidRegistration> { service.register("not-an-email", password) }
            assertThrows<AuthException.InvalidRegistration> { service.register("a@b.co", "short") }
            assertThrows<AuthException.InvalidRegistration> { service.register("a@b.co", "x".repeat(129)) }
        }
    }

    @Nested
    inner class Login {
        private fun givenStoredUser() {
            every { users.findByEmail("tester@test.dev") } returns user
            every { identities.findByProviderAndSubject(UserIdentity.LOCAL, user.id.toString()) } returns
                UserIdentity(user = user, provider = UserIdentity.LOCAL, subject = user.id.toString(), passwordHash = "hashed:$password")
        }

        @Test
        fun `succeeds with the right password, ignoring email casing`() {
            givenStoredUser()

            val response = service.login("TESTER@test.dev", password)

            assertThat(response.accessToken).isEqualTo("access")
        }

        @Test
        fun `wrong password and unknown email fail with the same error`() {
            givenStoredUser()
            every { users.findByEmail("nobody@test.dev") } returns null

            val wrongPassword = assertThrows<AuthException.InvalidCredentials> { service.login("tester@test.dev", "nope") }
            val unknownEmail = assertThrows<AuthException.InvalidCredentials> { service.login("nobody@test.dev", password) }

            assertThat(wrongPassword.message).isEqualTo(unknownEmail.message)
        }

        @Test
        fun `an overlong password is rejected before it is hashed`() {
            givenStoredUser()

            assertThrows<AuthException.InvalidCredentials> {
                service.login("alice@example.com", "x".repeat(AuthService.MAX_PASSWORD_LENGTH + 1))
            }

            verify(exactly = 0) { passwordEncoder.matches(any(), any()) }
        }

        @Test
        fun `unknown email still runs a password check so timing does not reveal the account exists`() {
            every { users.findByEmail(any()) } returns null

            assertThrows<AuthException.InvalidCredentials> { service.login("nobody@test.dev", password) }

            verify(exactly = 1) { passwordEncoder.matches(password, any()) }
        }
    }
}
