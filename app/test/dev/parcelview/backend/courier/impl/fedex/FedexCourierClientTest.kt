package dev.parcelview.backend.courier.impl.fedex

import com.google.common.truth.Truth.assertThat
import dev.parcelview.backend.config.courierRestClientBuilder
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

class FedexCourierClientTest {

    private val baseUrl = "https://fedex.test"
    private val trackingUrl = "$baseUrl/track/v1/trackingnumbers"
    private val builder = courierRestClientBuilder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val restClient = builder.build()
    private val tokenProvider = FedexOAuthClientProvider(
        restClient, tokenRepositoryWithToken("fedex"), "$baseUrl/oauth", "client-id", "client-secret",
    )
    private val client = FedexCourierClient(restClient, tokenProvider, baseUrl)

    private fun respondWith(fixture: String) {
        server.expect(requestTo(trackingUrl))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(fixture("fedex/$fixture"), MediaType.APPLICATION_JSON))
    }

    @Test
    fun `sends the tracking number with the bearer token`() = runTest {
        server.expect(requestTo(trackingUrl))
            .andExpect(header("Authorization", "Bearer test-token"))
            .andExpect(jsonPath("$.trackingInfo[0].trackingNumberInfo.trackingNumber").value("111111111111"))
            .andRespond(withSuccess(fixture("fedex/in-transit"), MediaType.APPLICATION_JSON))

        client.fetchTracking("111111111111")

        server.verify()
    }

    @Test
    fun `maps an in-transit parcel`() = runTest {
        respondWith("in-transit")

        val tracking = client.fetchTracking("111111111111")

        assertThat(tracking.trackingNumber).isEqualTo("111111111111")
        assertThat(tracking.courier).isEqualTo("fedex")
        assertThat(tracking.status).isEqualTo(ParcelStatus.IN_TRANSIT)
        assertThat(tracking.statusDetail).isEqualTo("Package received at FedEx facility")
        assertThat(tracking.lastLocation).isEqualTo("Portland, OR")
        assertThat(tracking.events.map { it.eventCode }).containsExactly("AR", "PU").inOrder()
        assertThat(tracking.events.map { it.status }).containsExactly(
            ParcelStatus.IN_TRANSIT, ParcelStatus.PICKED_UP,
        ).inOrder()
    }

    @Test
    fun `maps a delivery exception`() = runTest {
        respondWith("exception")

        val tracking = client.fetchTracking("111111111111")

        assertThat(tracking.status).isEqualTo(ParcelStatus.EXCEPTION)
        assertThat(tracking.statusDetail).isEqualTo("Customer not available or business closed")
        assertThat(tracking.events.map { it.eventCode }).containsExactly("DE", "AR", "PU").inOrder()
        assertThat(tracking.events.map { it.status }).containsExactly(
            ParcelStatus.EXCEPTION, ParcelStatus.IN_TRANSIT, ParcelStatus.PICKED_UP,
        ).inOrder()
    }

    @Test
    fun `estimated delivery is the estimated delivery entry, not the first date`() = runTest {
        respondWith("in-transit")

        assertThat(client.fetchTracking("111111111111").estimatedDelivery)
            .isEqualTo(Instant.parse("2026-12-05T20:00:00-08:00"))
    }

    @Test
    fun `a delivered parcel has no estimated delivery`() = runTest {
        respondWith("delivered")

        val tracking = client.fetchTracking("222222222222")

        assertThat(tracking.status).isEqualTo(ParcelStatus.DELIVERED)
        assertThat(tracking.estimatedDelivery).isNull()
    }

    @Test
    fun `a not-found error inside a 200 means the tracking number is not found`() = runTest {
        respondWith("not-found")

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("333333333333") }
    }

    @Test
    fun `any other error inside a 200 means the courier is unavailable`() = runTest {
        respondWith("error")

        assertThrows<TrackingException.TrackingUnavailableException> { client.fetchTracking("333333333333") }
    }

    @Test
    fun `http 404 means the tracking number is not found`() = runTest {
        server.expect(requestTo(trackingUrl)).andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("missing") }
    }

    @Test
    fun `http 500 means the courier is unavailable`() = runTest {
        server.expect(requestTo(trackingUrl)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR))

        assertThrows<TrackingException.TrackingUnavailableException> { client.fetchTracking("any") }
    }

    @Test
    fun `an unexpected response shape is malformed`() = runTest {
        server.expect(requestTo(trackingUrl))
            .andRespond(withSuccess("""{"unexpected": true}""", MediaType.APPLICATION_JSON))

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

        assertThat(client.fetchTracking("111111111111").status).isEqualTo(ParcelStatus.IN_TRANSIT)
    }
}
