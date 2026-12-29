package dev.parcelview.backend.controller.data

import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.TrackingEvent
import java.time.Instant

data class TrackingEventResponse(
    val timestamp: Instant,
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
