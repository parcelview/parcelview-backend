package dev.parcelview.backend.controller.data

import java.time.Instant
import com.google.common.truth.Truth.assertThat
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.entity.TrackingEvent
import java.util.UUID
import org.junit.jupiter.api.Test
import tools.jackson.databind.JsonNode
import tools.jackson.module.kotlin.jacksonObjectMapper

class TrackingResponseTest {

    private val mapper = jacksonObjectMapper()

    private val older = Instant.parse("2026-12-01T10:00:00Z")
    private val newer = Instant.parse("2026-12-02T15:30:00Z")

    private val tracking = Tracking(
        id = UUID.randomUUID(),
        trackingNumber = "1Z999AA10123456784",
        courier = "ups",
        status = ParcelStatus.IN_TRANSIT,
        estimatedDelivery = Instant.parse("2026-12-05T00:00:00Z"),
        lastUpdated = newer,
        events = mutableSetOf(
            event(older, ParcelStatus.PICKED_UP, "P"),
            event(newer, ParcelStatus.IN_TRANSIT, "I"),
        ),
    )

    @Test
    fun `writes timestamps as ISO-8601 strings`() {
        val json = mapper.valueToTree<JsonNode>(tracking.toResponse())

        assertThat(json["lastUpdated"].asString()).isEqualTo("2026-12-02T15:30:00Z")
        assertThat(json["estimatedDelivery"].asString()).isEqualTo("2026-12-05T00:00:00Z")
    }

    @Test
    fun `lists events newest first`() {
        val response = tracking.toResponse()

        assertThat(response.events.map { it.timestamp }).containsExactly(newer, older).inOrder()
    }

    @Test
    fun `does not expose database ids`() {
        val json = mapper.valueToTree<JsonNode>(tracking.toResponse())

        assertThat(json.propertyNames()).doesNotContain("id")
        assertThat(json["events"][0].propertyNames()).containsNoneOf("id", "trackingId", "courier")
    }

    private fun event(timestamp: Instant, status: ParcelStatus, code: String) = TrackingEvent(
        id = UUID.randomUUID(),
        timestamp = timestamp,
        courier = Courier.UPS,
        status = status,
        eventCode = code,
        trackingId = UUID.randomUUID(),
    )
}
