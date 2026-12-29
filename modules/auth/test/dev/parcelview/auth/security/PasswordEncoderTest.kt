package dev.parcelview.auth.security

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class PasswordEncoderTest {

    private val encoder = PasswordConfig().passwordEncoder()
    private val password = "password123"

    @Test
    fun `hash is tagged with its algorithm and never contains the password`() {
        val hash = encoder.encode(password) ?: throw AssertionError("encoder returned no hash")

        assertThat(hash).startsWith("\$argon2id\$")
        assertThat(hash).doesNotContain(password)
    }

    @Test
    fun `same password hashes differently each time because of the random salt`() {
        val first = encoder.encode(password)
        val second = encoder.encode(password)

        assertThat(first).isNotEqualTo(second)
        assertThat(encoder.matches(password, first)).isTrue()
        assertThat(encoder.matches(password, second)).isTrue()
    }

    @Test
    fun `wrong password does not match`() {
        val hash = encoder.encode(password)

        assertThat(encoder.matches("wrong_password", hash)).isFalse()
    }

    @Test
    fun `long passwords are fully used, not truncated`() {
        val long = "ü".repeat(100)
        val hash = encoder.encode(long)

        assertThat(encoder.matches(long, hash)).isTrue()
        assertThat(encoder.matches("ü".repeat(99) + "u", hash)).isFalse()
    }
}
