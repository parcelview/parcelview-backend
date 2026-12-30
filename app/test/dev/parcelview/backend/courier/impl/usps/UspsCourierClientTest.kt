package dev.parcelview.backend.courier.impl.usps

import com.google.common.truth.Truth.assertThat
import dev.parcelview.backend.config.courierRestClientBuilder
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.courier.impl.fixture
import dev.parcelview.backend.courier.impl.tokenRepositoryWithToken
import dev.parcelview.backend.service.exceptions.TrackingException
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess

class UspsCourierClientTest {

    private val baseUrl = "https://usps.test"
    private val trackingUrl = "$baseUrl/tracking/v3r2/tracking"
    private val builder = courierRestClientBuilder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val restClient = builder.build()
    private val tokenProvider = UspsOAuthTokenProvider(
        restClient, tokenRepositoryWithToken(Courier.USPS.id), "$baseUrl/oauth", "client-id", "client-secret",
    )
    private val client = UspsCourierClient(restClient, tokenProvider, baseUrl)

    private fun respondWith(fixture: String) {
        server.expect(requestTo(trackingUrl))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(fixture("usps/$fixture"), MediaType.APPLICATION_JSON))
    }

    @Test
    fun `sends the tracking number with the bearer token`() = runTest {
        server.expect(requestTo(trackingUrl))
            .andExpect(header("Authorization", "Bearer test-token"))
            .andExpect(jsonPath("$[0].trackingNumber").value("9400111111111111111111"))
            .andRespond(withSuccess(fixture("usps/in-transit"), MediaType.APPLICATION_JSON))

        client.fetchTracking("9400111111111111111111")

        server.verify()
    }

    @Test
    fun `maps an in-transit parcel`() = runTest {
        respondWith("in-transit")

        val tracking = client.fetchTracking("9400111111111111111111")

        assertThat(tracking.trackingNumber).isEqualTo("9400111111111111111111")
        assertThat(tracking.courier).isEqualTo(Courier.USPS.id)
        assertThat(tracking.status).isEqualTo(ParcelStatus.OUT_FOR_DELIVERY)
        assertThat(tracking.statusDetail).isEqualTo("Your item is out for delivery in PORTLAND, OR.")
        assertThat(tracking.lastLocation).isEqualTo("Portland, OR")
        assertThat(tracking.events.map { it.eventCode }).containsExactly("OF", "10", "01").inOrder()
        assertThat(tracking.events.map { it.status }).containsExactly(
            ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.IN_TRANSIT, ParcelStatus.PICKED_UP,
        ).inOrder()
    }

    @Test
    fun `maps a failed delivery attempt to an exception`() = runTest {
        respondWith("exception")

        val tracking = client.fetchTracking("9400111111111111111111")

        assertThat(tracking.status).isEqualTo(ParcelStatus.EXCEPTION)
        assertThat(tracking.events.map { it.eventCode }).containsExactly("02", "OF", "10", "01").inOrder()
        assertThat(tracking.events.map { it.status }).containsExactly(
            ParcelStatus.EXCEPTION, ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.IN_TRANSIT, ParcelStatus.PICKED_UP,
        ).inOrder()
    }

    @Test
    fun `estimated delivery is the predicted delivery date, not the latest scan`() = runTest {
        respondWith("in-transit")

        assertThat(client.fetchTracking("9400111111111111111111").estimatedDelivery)
            .isEqualTo(Instant.parse("2026-12-05T00:00:00Z"))
    }

    @Test
    fun `estimated delivery is null when USPS gives none`() = runTest {
        respondWith("no-eta")

        assertThat(client.fetchTracking("9400333333333333333333").estimatedDelivery).isNull()
    }

    @Test
    fun `maps a delivered parcel`() = runTest {
        respondWith("delivered")

        assertThat(client.fetchTracking("9400222222222222222222").status).isEqualTo(ParcelStatus.DELIVERED)
    }

    @Test
    fun `a parcel with no events yet has no location or events`() = runTest {
        respondWith("no-events")

        val tracking = client.fetchTracking("9400444444444444444444")

        assertThat(tracking.status).isEqualTo(ParcelStatus.UNKNOWN)
        assertThat(tracking.lastLocation).isNull()
        assertThat(tracking.events).isEmpty()
    }

    @Test
    fun `no results means the tracking number is not found`() = runTest {
        respondWith("no-results")

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("missing") }
    }

    @Test
    fun `http 404 means the tracking number is not found`() = runTest {
        server.expect(requestTo(trackingUrl)).andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("missing") }
    }

    @Test
    fun `http 503 means the courier is unavailable`() = runTest {
        server.expect(requestTo(trackingUrl)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE))

        assertThrows<TrackingException.TrackingUnavailableException> { client.fetchTracking("any") }
    }

    @Test
    fun `an unexpected response shape is malformed`() = runTest {
        server.expect(requestTo(trackingUrl))
            .andRespond(withSuccess("""[{"unexpected": true}]""", MediaType.APPLICATION_JSON))

        assertThrows<TrackingException.TrackingMalformedException> { client.fetchTracking("any") }
    }

    @Test
    fun `an empty response body is malformed`() = runTest {
        server.expect(requestTo(trackingUrl)).andRespond(withSuccess())

        assertThrows<TrackingException.TrackingMalformedException> { client.fetchTracking("any") }
    }

    @Test
    fun `fields the courier adds later are ignored`() = runTest {
        respondWith("unknown-fields")

        assertThat(client.fetchTracking("9400111111111111111111").status).isEqualTo(ParcelStatus.OUT_FOR_DELIVERY)
    }
}
