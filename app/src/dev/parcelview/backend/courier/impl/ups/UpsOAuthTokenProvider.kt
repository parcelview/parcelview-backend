package dev.parcelview.backend.courier.impl.ups

import dev.parcelview.backend.config.condition.ConditionalOnNonBlankProperties
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.auth.BaseOAuthTokenProvider
import dev.parcelview.backend.courier.auth.OAuthToken
import dev.parcelview.backend.repository.OAuthTokenRepository
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

@Component
@ConditionalOnNonBlankProperties(
    prefix = "courier.ups.oauth",
    name = ["token-url", "client-id", "client-secret"]
)
class UpsOAuthTokenProvider(
    private val restClient: RestClient,
    tokenRepository: OAuthTokenRepository,
    @Value("\${courier.ups.oauth.token-url}") private val tokenUrl: String,
    @Value("\${courier.ups.oauth.client-id}") private val clientId: String,
    @Value("\${courier.ups.oauth.client-secret}") private val clientSecret: String,
) : BaseOAuthTokenProvider(tokenRepository) {

    override val courier: Courier = Courier.UPS

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun requestNewToken(): OAuthToken {
        val responseBody = restClient.post()
            .uri(tokenUrl)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .headers { it.setBasicAuth(clientId, clientSecret) }
            .body("grant_type=client_credentials")
            .retrieve()
            .body<String>()
            ?: error("UPS OAuth returned an empty response")

        (val accessToken, val expiresIn) = json.decodeFromString<UpsOAuthResponse>(responseBody)

        return OAuthToken(
            accessToken = accessToken,
            expiresAt = Clock.System.now().plus(expiresIn.toLong().seconds),
        )
    }

    @Serializable
    private data class UpsOAuthResponse(
        @SerialName("access_token") val accessToken: String,
        @SerialName("token_type") val tokenType: String,
        @SerialName("expires_in") val expiresIn: String,
    )
}
