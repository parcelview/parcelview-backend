package dev.parcelview.backend.courier.impl.ups

import com.google.common.truth.Truth.assertThat
import dev.parcelview.backend.config.courierRestClientBuilder
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.repository.OAuthTokenRepository
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import java.time.Duration
import java.time.Instant
import java.util.Base64
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess

class UpsOAuthTokenProviderTest {

    private val tokenUrl = "https://ups.test/security/v1/oauth/token"
    private val builder = courierRestClientBuilder()
    private val server = MockRestServiceServer.bindTo(builder).build()

    // An empty repository, so the provider has to request a new token.
    private val repository = mockk<OAuthTokenRepository>().apply {
        every { findByCourier(Courier.UPS.id) } returns null
        justRun { deleteByCourier(Courier.UPS.id) }
        every { save(any()) } answers { firstArg() }
    }
    private val provider = UpsOAuthTokenProvider(builder.build(), repository, tokenUrl, "client-id", "client-secret")

    @Test
    fun `requests a token with basic auth and parses the string expiry`() = runTest {
        val basic = Base64.getEncoder().encodeToString("client-id:client-secret".toByteArray())
        server.expect(requestTo(tokenUrl))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("Authorization", "Basic $basic"))
            .andExpect(content().contentType(MediaType.APPLICATION_FORM_URLENCODED))
            .andExpect(content().string("grant_type=client_credentials"))
            .andRespond(
                withSuccess(
                    """{"token_type":"Bearer","issued_at":"1765000000000","client_id":"client-id","access_token":"ups-token","expires_in":"14399","status":"approved"}""",
                    MediaType.APPLICATION_JSON,
                )
            )

        val token = provider.getToken()

        server.verify()
        assertThat(token.accessToken).isEqualTo("ups-token")
        assertThat(token.expiresAt).isGreaterThan(Instant.now().plus(Duration.ofHours(3)))
    }
}
