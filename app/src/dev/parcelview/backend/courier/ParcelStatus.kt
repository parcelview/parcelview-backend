package dev.parcelview.backend.courier

enum class ParcelStatus {
    DELIVERED,
    OUT_FOR_DELIVERY,
    IN_TRANSIT,
    PICKED_UP,
    EXCEPTION,
    UNKNOWN
}