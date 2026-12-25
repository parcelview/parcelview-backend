package dev.parcelview.backend.service.data

import dev.parcelview.backend.entity.SavedParcel
import dev.parcelview.backend.entity.Tracking

class TrackedSavedParcel(
    val parcel: SavedParcel,
    val tracking: Tracking?,
    val trackingError: String?,
)
