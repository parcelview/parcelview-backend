package dev.parcelview.backend.controller.data

import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.service.data.TrackedSavedParcel
import java.util.UUID

data class SavedParcelResponse(
    val id: UUID,
    val courier: String,
    val trackingNumber: String,
    val nickname: String?,
    val tracking: Tracking?,
    val trackingError: String?,
)

fun TrackedSavedParcel.toResponse() = SavedParcelResponse(
    id = parcel.id,
    courier = parcel.courier,
    trackingNumber = parcel.trackingNumber,
    nickname = parcel.nickname,
    tracking = tracking,
    trackingError = trackingError,
)
