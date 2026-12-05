package dev.parcelview.backend.courier

object CourierMapping {
    fun formatLocation(city: String?, state: String?): String? =
        listOfNotNull(city, state)
            .joinToString(", ")
            .ifBlank { null }

    fun normaliseStatus(raw: String): ParcelStatus = when {
        raw.contains("delivered", ignoreCase = true) -> ParcelStatus.DELIVERED
        raw.contains("out for delivery", ignoreCase = true) -> ParcelStatus.OUT_FOR_DELIVERY
        raw.contains("arrived", ignoreCase = true) ||
                raw.contains("departed", ignoreCase = true) ||
                raw.contains("in transit", ignoreCase = true) -> ParcelStatus.IN_TRANSIT

        raw.contains("picked up", ignoreCase = true) ||
                raw.contains("in possession", ignoreCase = true) -> ParcelStatus.PICKED_UP

        else -> ParcelStatus.UNKNOWN
    }
}