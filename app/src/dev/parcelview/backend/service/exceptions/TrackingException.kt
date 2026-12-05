package dev.parcelview.backend.service.exceptions

import dev.parcelview.backend.courier.Courier

sealed class TrackingException(message: String, cause: Throwable? = null) : RuntimeException(message, cause) {

    class TrackingNotFoundException(val courier: Courier, val trackingNumber: String) :
        TrackingException("Tracking number $trackingNumber was not found")

    class TrackingUnavailableException(val courier: Courier, val trackingNumber: String, cause: Throwable) :
        TrackingException("Courier is currently unavailable", cause)

    class TrackingMalformedException(val courier: Courier, val trackingNumber: String, cause: Throwable) :
        TrackingException("Courier returned an unexpected response", cause)

    class CourierNotFoundException(val courier: String, val supportedCouriers: Collection<String>) :
        TrackingException("Courier $courier is not supported. Supported couriers are: ${supportedCouriers.joinToString(", ")}")
}
