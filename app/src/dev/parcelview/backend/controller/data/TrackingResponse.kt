package dev.parcelview.backend.controller.data

import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.Tracking
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant

data class TrackingResponse(
    val trackingNumber: String,
    val courier: String,
    @field:Schema(
        description = "Normalised status. EXCEPTION means the parcel needs attention (failed delivery attempt, delay, return to sender). "
    )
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
