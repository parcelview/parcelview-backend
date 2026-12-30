package dev.parcelview.backend.courier.impl.ontrac

import com.google.common.truth.Truth.assertThat
import dev.parcelview.backend.config.courierRestClientBuilder
import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.courier.impl.fixture
import dev.parcelview.backend.service.exceptions.TrackingException
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess

class OnTracCourierClientTest {

    private val baseUrl = "https://ontrac.test"
    private val builder = courierRestClientBuilder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = OnTracCourierClient(builder.build(), baseUrl)

    private fun respondWith(number: String, fixture: String) {
        server.expect(requestTo("$baseUrl/PackageServices/tracking/$number"))
            .andExpect(method(HttpMethod.GET))
            .andRespond(withSuccess(fixture("ontrac/$fixture"), MediaType.APPLICATION_JSON))
    }

    @Test
    fun `maps an in-transit parcel`() = runTest {
        respondWith("C11111111111", "in-transit")

        val tracking = client.fetchTracking("C11111111111")

        assertThat(tracking.trackingNumber).isEqualTo("C11111111111")
        assertThat(tracking.courier).isEqualTo("ontrac")
        assertThat(tracking.status).isEqualTo(ParcelStatus.OUT_FOR_DELIVERY)
        assertThat(tracking.statusDetail).isEqualTo("Package is out for delivery")
        assertThat(tracking.lastLocation).isEqualTo("Portland, OR")
        assertThat(tracking.estimatedDelivery).isEqualTo(Instant.parse("2026-12-05T01:00:00Z"))
        assertThat(tracking.events.map { it.eventCode }).containsExactly("OFD", "ARR", "PU")
        assertThat(tracking.events.map { it.status }).containsExactly(
            ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.IN_TRANSIT, ParcelStatus.PICKED_UP,
        ).inOrder()
        server.verify()
    }

    @Test
    fun `maps a failed delivery attempt to an exception`() = runTest {
        respondWith("C11111111111", "exception")

        val tracking = client.fetchTracking("C11111111111")

        assertThat(tracking.status).isEqualTo(ParcelStatus.EXCEPTION)
        assertThat(tracking.statusDetail).isEqualTo("Delivery attempted, no one available to sign")
        assertThat(tracking.events.map { it.eventCode }).containsExactly("DA", "OFD", "ARR", "PU").inOrder()
        assertThat(tracking.events.first().status).isEqualTo(ParcelStatus.EXCEPTION)
    }

    @Test
    fun `maps a delivered parcel`() = runTest {
        respondWith("C22222222222", "delivered")

        val tracking = client.fetchTracking("C22222222222")

        assertThat(tracking.status).isEqualTo(ParcelStatus.DELIVERED)
    }

    @Test
    fun `estimated delivery is null when the courier gives none`() = runTest {
        respondWith("C33333333333", "no-eta")

        assertThat(client.fetchTracking("C33333333333").estimatedDelivery).isNull()
    }

    @Test
    fun `a parcel with no events yet is unknown with no events`() = runTest {
        respondWith("C44444444444", "no-events")

        val tracking = client.fetchTracking("C44444444444")

        assertThat(tracking.status).isEqualTo(ParcelStatus.UNKNOWN)
        assertThat(tracking.lastLocation).isNull()
        assertThat(tracking.events).isEmpty()
    }

    @Test
    fun `no packages means the tracking number is not found`() = runTest {
        respondWith("missing", "no-packages")

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("missing") }
    }

    @Test
    fun `http 404 means the tracking number is not found`() = runTest {
        server.expect(requestTo("$baseUrl/PackageServices/tracking/missing")).andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertThrows<TrackingException.TrackingNotFoundException> { client.fetchTracking("missing") }
    }

    @Test
    fun `http 500 means the courier is unavailable`() = runTest {
        server.expect(requestTo("$baseUrl/PackageServices/tracking/any")).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR))

        assertThrows<TrackingException.TrackingUnavailableException> { client.fetchTracking("any") }
    }

    @Test
    fun `an unexpected response shape is malformed`() = runTest {
        server.expect(requestTo("$baseUrl/PackageServices/tracking/any"))
            .andRespond(withSuccess("""{"unexpected": true}""", MediaType.APPLICATION_JSON))

        assertThrows<TrackingException.TrackingMalformedException> { client.fetchTracking("any") }
    }

    @Test
    fun `an empty response body is malformed`() = runTest {
        server.expect(requestTo("$baseUrl/PackageServices/tracking/any")).andRespond(withSuccess())

        assertThrows<TrackingException.TrackingMalformedException> { client.fetchTracking("any") }
    }

    @Test
    fun `fields the courier adds later are ignored`() = runTest {
        respondWith("C11111111111", "unknown-fields")

        assertThat(client.fetchTracking("C11111111111").status).isEqualTo(ParcelStatus.OUT_FOR_DELIVERY)
    }
}
