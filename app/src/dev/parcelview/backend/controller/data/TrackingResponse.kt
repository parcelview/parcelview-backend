package dev.parcelview.backend.controller.data

import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.Tracking
import java.time.Instant

data class TrackingResponse(
    val trackingNumber: String,
    val courier: String,
    val status: ParcelStatus,
    val statusDetail: String?,
    val estimatedDelivery: Instant?,
    val lastLocation: String?,
    val lastUpdated: Instant,
    /** Newest first. */
    val events: List<TrackingEventResponse>,
)

fun Tracking.toResponse() = TrackingResponse(
    trackingNumber = trackingNumber,
    courier = courier,
    status = status,
    statusDetail = statusDetail,
    estimatedDelivery = estimatedDelivery,
    lastLocation = lastLocation,
    lastUpdated = lastUpdated,
    events = events.sortedByDescending { it.timestamp }.map { it.toResponse() },
)
