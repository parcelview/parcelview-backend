package dev.parcelview.backend.controller.data

import dev.parcelview.backend.service.data.TrackedSavedParcel

data class SavedParcelResponse(
    val id: String,
    val courier: String,
    val trackingNumber: String,
    val nickname: String?,
    val tracking: TrackingResponse?,
    val trackingError: String?,
)

fun TrackedSavedParcel.toResponse() = SavedParcelResponse(
    id = parcel.id.toString(),
    courier = parcel.courier,
    trackingNumber = parcel.trackingNumber,
    nickname = parcel.nickname,
    tracking = tracking?.toResponse(),
    trackingError = trackingError,
)
