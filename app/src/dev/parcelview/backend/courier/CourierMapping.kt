package dev.parcelview.backend.courier

object CourierMapping {
    fun formatLocation(city: String?, state: String?): String? =
        listOfNotNull(city, state)
            .joinToString(", ")
            .ifBlank { null }

    fun normaliseStatus(raw: String): ParcelStatus {
        val text = raw.lowercase()
        return when {
            FAILED_DELIVERY.any { it in text } -> ParcelStatus.EXCEPTION
            "delivered" in text -> ParcelStatus.DELIVERED
            EXCEPTION.any { it in text } -> ParcelStatus.EXCEPTION
            "out for delivery" in text -> ParcelStatus.OUT_FOR_DELIVERY
            IN_TRANSIT.any { it in text } -> ParcelStatus.IN_TRANSIT
            PICKED_UP.any { it in text } -> ParcelStatus.PICKED_UP
            else -> ParcelStatus.UNKNOWN
        }
    }

    private val FAILED_DELIVERY = listOf(
        "not delivered", "undeliverable", "unable to deliver", "could not be delivered",
        "return to sender", "returned to sender", "returning to sender",
        "return to shipper", "returned to shipper", "returning to shipper",
    )

    private val EXCEPTION = listOf(
        "exception", "delay", "attempt", "missed", "alert", "notice left", "refused", "damaged", "lost",
        "held", "on hold", "cancel", "incorrect address", "insufficient address",
    )

    private val IN_TRANSIT = listOf("arrived", "departed", "in transit")

    private val PICKED_UP = listOf("picked up", "in possession")
}
