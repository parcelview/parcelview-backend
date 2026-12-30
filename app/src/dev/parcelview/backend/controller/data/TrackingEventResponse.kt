package dev.parcelview.backend.controller.data

import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.TrackingEvent
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

data class TrackingEventResponse(
    val timestamp: Instant,
    @field:Schema(
        description = "Normalised status. EXCEPTION means the parcel needs attention (failed delivery attempt, delay, return to sender)."
    )
    val status: ParcelStatus,
    val description: String?,
    val location: String?,
    val eventCode: String,
)

fun TrackingEvent.toResponse() = TrackingEventResponse(
    timestamp = timestamp,
    status = status,
    description = description,
    location = location,
    eventCode = eventCode,
)
