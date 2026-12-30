package dev.parcelview.backend.courier.impl.ups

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
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess

class UpsCourierClientTest {

    private val baseUrl = "https://ups.test"
    private fun trackingUrl(trackingNumber: String) = "$baseUrl/api/track/v1/details/$trackingNumber?locale=en_US"
    private val builder = courierRestClientBuilder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val restClient = builder.build()
    private val tokenProvider = UpsOAuthTokenProvider(
        restClient, tokenRepositoryWithToken(Courier.UPS.id), "$baseUrl/oauth", "client-id", "client-secret",
    )
    private val client = UpsCourierClient(restClient, tokenProvider, baseUrl)

    private fun respondWith(trackingNumber: String, fixture: String) {
        server.expect(requestTo(trackingUrl(trackingNumber)))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(fixture("ups/$fixture"), MediaType.APPLICATION_JSON))
    }

    private fun respondWithError(trackingNumber: String, status: HttpStatus) {
        server.expect(requestTo(trackingUrl(trackingNumber)))
            .andRespond(withStatus(status).body(fixture("ups/error")).contentType(MediaType.APPLICATION_JSON))
    }

    @Test
    fun `sends the tracking number with the bearer token and UPS transaction headers`() = runTest {
        server.expect(requestTo(trackingUrl("1Z023E2X0214323462")))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("Authorization", "Bearer test-token"))
            .andExpect(header("transactionSrc", "parcelview"))
            .andExpect { request -> assertThat(request.headers.getFirst("transId")).hasLength(32) }
            .andRespond(withSuccess(fixture("ups/docs-sample"), MediaType.APPLICATION_JSON))

        client.fetchTracking("1Z023E2X0214323462")

        server.verify()
    }

    @Test
    fun `maps an in-transit parcel`() = runTest {
        respondWith("1Z999AA10123456784", "in-transit")

        val tracking = client.fetchTracking("1Z999AA10123456784")

        assertThat(tracking.trackingNumber).isEqualTo("1Z999AA10123456784")
        assertThat(tracking.courier).isEqualTo(Courier.UPS.id)
        assertThat(tracking.status).isEqualTo(ParcelStatus.OUT_FOR_DELIVERY)
        assertThat(tracking.statusDetail).isEqualTo("Out For Delivery Today")
        assertThat(tracking.lastLocation).isEqualTo("Portland, OR")
        assertThat(tracking.events.map { it.eventCode }).containsExactly("OT", "AR", "DP", "XD").inOrder()
        assertThat(tracking.events.map { it.status }).containsExactly(
            ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.IN_TRANSIT, ParcelStatus.IN_TRANSIT, ParcelStatus.PICKED_UP,
        ).inOrder()
    }

    @Test
    fun `an exception status type maps to an exception when the text is not recognised`() = runTest {
        respondWith("1Z999AA10123456784", "exception")

        val tracking = client.fetchTracking("1Z999AA10123456784")

        assertThat(tracking.status).isEqualTo(ParcelStatus.EXCEPTION)
        assertThat(tracking.statusDetail).isEqualTo("The receiver was not available for delivery.")
        assertThat(tracking.events.first().eventCode).isEqualTo("RE")
        assertThat(tracking.events.first().status).isEqualTo(ParcelStatus.EXCEPTION)
    }

    @Test
    fun `event timestamps use the GMT date and time`() = runTest {
        respondWith("1Z999AA10123456784", "in-transit")

        assertThat(client.fetchTracking("1Z999AA10123456784").events.first().timestamp)
            .isEqualTo(Instant.parse("2026-12-04T15:15:00Z"))
    }

    @Test
    fun `event timestamps fall back to the local date and time without GMT`() = runTest {
        respondWith("1Z999AA10123456786", "no-eta")

        assertThat(client.fetchTracking("1Z999AA10123456786").events.first().timestamp)
            .isEqualTo(Instant.parse("2026-12-02T19:30:00Z"))
    }

    @Test
    fun `estimated delivery is the scheduled delivery date`() = runTest {
        respondWith("1Z999AA10123456784", "in-transit")

        assertThat(client.fetchTracking("1Z999AA10123456784").estimatedDelivery)
            .isEqualTo(Instant.parse("2026-12-05T00:00:00Z"))
    }

    @Test
    fun `estimated delivery is null when UPS gives none`() = runTest {
        respondWith("1Z999AA10123456786", "no-eta")

        val tracking = client.fetchTracking("1Z999AA10123456786")

        assertThat(tracking.estimatedDelivery).isNull()
        assertThat(tracking.status).isEqualTo(ParcelStatus.IN_TRANSIT)
    }

    @Test
    fun `a parcel with no activity yet has no location or events`() = runTest {
        respondWith("1Z999AA10123456787", "no-activity")

        val tracking = client.fetchTracking("1Z999AA10123456787")

        assertThat(tracking.status).isEqualTo(ParcelStatus.UNKNOWN)
        assertThat(tracking.lastLocation).isNull()
        assertThat(tracking.events).isEmpty()
    }

    @Test
    fun `a warning with no package means the tracking number is not found`() = runTest {
        respondWith("missing", "not-found")

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("missing") }
    }

    @Test
    fun `http 404 with a UPS error body means the tracking number is not found`() = runTest {
        respondWithError("missing", HttpStatus.NOT_FOUND)

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("missing") }
    }

    @ParameterizedTest
    @EnumSource(value = HttpStatus::class, names = ["BAD_REQUEST", "FORBIDDEN", "INTERNAL_SERVER_ERROR", "SERVICE_UNAVAILABLE"])
    fun `other UPS error responses mean the courier is unavailable`(status: HttpStatus) = runTest {
        respondWithError("any", status)

        assertThrows<TrackingException.TrackingUnavailableException> { client.fetchTracking("any") }
    }

    @Test
    fun `an unexpected response shape is malformed`() = runTest {
        server.expect(requestTo(trackingUrl("any")))
            .andRespond(withSuccess("""{"unexpected": true}""", MediaType.APPLICATION_JSON))

        assertThrows<TrackingException.TrackingMalformedException> { client.fetchTracking("any") }
    }

    @Test
    fun `an empty response body is malformed`() = runTest {
        server.expect(requestTo(trackingUrl("any"))).andRespond(withSuccess())

        assertThrows<TrackingException.TrackingMalformedException> { client.fetchTracking("any") }
    }

    @Test
    fun `maps the sample response from the UPS docs, ignoring fields we don't map`() = runTest {
        respondWith("1Z023E2X0214323462", "docs-sample")

        val tracking = client.fetchTracking("1Z023E2X0214323462")

        assertThat(tracking.status).isEqualTo(ParcelStatus.DELIVERED)
        assertThat(tracking.lastLocation).isEqualTo("Wayne, NJ")
        assertThat(tracking.events.single().timestamp).isEqualTo(Instant.parse("2021-02-10T07:47:00Z"))
        assertThat(tracking.estimatedDelivery).isNull()
    }
}
