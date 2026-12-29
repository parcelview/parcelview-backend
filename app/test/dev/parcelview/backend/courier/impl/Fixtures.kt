package dev.parcelview.backend.courier.impl

import dev.parcelview.backend.entity.OAuthTokenEntity
import dev.parcelview.backend.repository.OAuthTokenRepository
import io.mockk.every
import io.mockk.mockk
import java.time.Duration
import java.time.Instant

fun fixture(path: String): String =
    checkNotNull(object {}.javaClass.getResource("/$path.json")) { "Missing fixture $path" }.readText()

/** A token repository that already holds a valid token, so no token request is made. */
fun tokenRepositoryWithToken(courier: String, token: String = "test-token"): OAuthTokenRepository =
    mockk<OAuthTokenRepository>().apply {
        every { findByCourier(courier) } returns
                OAuthTokenEntity(courier = courier, accessToken = token, expiresAt = Instant.now().plus(Duration.ofHours(1)))
    }
