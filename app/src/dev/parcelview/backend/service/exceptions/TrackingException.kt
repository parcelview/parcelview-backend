package dev.parcelview.backend.service.exceptions

import dev.parcelview.api.ApiException
import dev.parcelview.backend.courier.Courier
import org.springframework.http.HttpStatus

sealed class TrackingException(code: String, status: HttpStatus, message: String, cause: Throwable? = null) :
    ApiException(code, status, message, cause) {

    /** The courier does not know this tracking number. */
    class TrackingNotFoundException(val courier: Courier, val trackingNumber: String) :
        TrackingException("TRACKING_NOT_FOUND", HttpStatus.NOT_FOUND, "Tracking number $trackingNumber was not found")

    /** Network failure, timeout or 5xx from the courier. */
    class TrackingUnavailableException(val courier: Courier, val trackingNumber: String, cause: Throwable) :
        TrackingException("COURIER_UNAVAILABLE", HttpStatus.SERVICE_UNAVAILABLE, "Courier is currently unavailable", cause)

    /** The courier answered, but with something we could not read. */
    class TrackingMalformedException(val courier: Courier, val trackingNumber: String, cause: Throwable) :
        TrackingException("COURIER_BAD_RESPONSE", HttpStatus.BAD_GATEWAY, "Courier returned an unexpected response", cause)

    class CourierNotFoundException(val courier: String, val supportedCouriers: Collection<String>) :
        TrackingException(
            "COURIER_NOT_SUPPORTED",
            HttpStatus.BAD_REQUEST,
            "Courier $courier is not supported. Supported couriers are: ${supportedCouriers.joinToString(", ")}",
        )
}
