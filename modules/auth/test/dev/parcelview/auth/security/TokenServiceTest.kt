package dev.parcelview.auth.security

import com.google.common.truth.Truth.assertThat
import dev.parcelview.auth.AuthProperties
import java.security.KeyPairGenerator
import java.time.Duration
import java.util.Base64
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.mock.env.MockEnvironment
import org.springframework.security.oauth2.jwt.JwtValidationException

class TokenServiceTest {

    private val properties = AuthProperties(issuer = "https://parcelview.test/api", accessTokenTtl = Duration.ofMinutes(15))
    private val keyConfig = JwtKeyConfig(properties, MockEnvironment())
    private val signingKey = keyConfig.signingKey()
    private val decoder = keyConfig.jwtDecoder(signingKey)

    private fun tokenService(clock: Clock = Clock.System) =
        TokenService(keyConfig.jwtEncoder(signingKey), signingKey, properties, clock)

    @Test
    fun `issued token round-trips through the decoder with expected claims`() {
        val userId = UUID.randomUUID()

        val issued = tokenService().issueAccessToken(userId)
        val jwt = decoder.decode(issued.value)

        assertThat(jwt.subject).isEqualTo(userId.toString())
        assertThat(jwt.issuer.toString()).isEqualTo("https://parcelview.test/api")
        assertThat(jwt.headers["kid"]).isEqualTo(signingKey.keyID)
        assertThat(issued.expiresInSeconds).isEqualTo(15 * 60)
    }

    @Test
    fun `expired token is rejected`() {
        val anHourAgo = object : Clock {
            override fun now() = Instant.fromEpochMilliseconds(System.currentTimeMillis() - 3_600_000)
        }
        val issued = tokenService(anHourAgo).issueAccessToken(UUID.randomUUID())

        assertThrows<JwtValidationException> { decoder.decode(issued.value) }
    }

    @Test
    fun `token from a different issuer is rejected`() {
        val otherProps = properties.copy(issuer = "https://evil.test")
        val forged = TokenService(keyConfig.jwtEncoder(signingKey), signingKey, otherProps)
            .issueAccessToken(UUID.randomUUID())

        assertThrows<JwtValidationException> { decoder.decode(forged.value) }
    }

    @Test
    fun `token signed by a different key is rejected`() {
        val otherKeyConfig = JwtKeyConfig(properties, MockEnvironment())
        val otherKey = otherKeyConfig.signingKey()
        val forged = TokenService(otherKeyConfig.jwtEncoder(otherKey), otherKey, properties)
            .issueAccessToken(UUID.randomUUID())

        assertThrows<Exception> { decoder.decode(forged.value) }
    }

    @Nested
    inner class KeyLoading {
        private val der = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
            .generateKeyPair().private.encoded
        private val base64 = Base64.getEncoder().encodeToString(der)

        @Test
        fun `parses single-line base64 and PEM to the same key`() {
            val pem = "-----BEGIN PRIVATE KEY-----\n${base64.chunked(64).joinToString("\n")}\n-----END PRIVATE KEY-----"

            val fromBase64 = JwtKeyConfig.parsePrivateKey(base64)
            val fromPem = JwtKeyConfig.parsePrivateKey(pem)

            assertThat(fromPem.first).isEqualTo(fromBase64.first)
        }

        @Test
        fun `refuses to start in prod without a key`() {
            val prod = MockEnvironment().apply { setActiveProfiles("prod") }

            assertThrows<SigningKeyException> { JwtKeyConfig(properties, prod).signingKey() }
        }

        @Test
        fun `rejects a key that is not base64`() {
            assertThrows<SigningKeyException> { JwtKeyConfig.parsePrivateKey("not a key!") }
        }

        @Test
        fun `rejects base64 that is not an RSA private key`() {
            val notAKey = Base64.getEncoder().encodeToString("hello".toByteArray())

            assertThrows<SigningKeyException> { JwtKeyConfig.parsePrivateKey(notAKey) }
        }
    }
}
