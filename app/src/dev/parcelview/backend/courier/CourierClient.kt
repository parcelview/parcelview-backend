package dev.parcelview.backend.courier

import dev.parcelview.backend.entity.Tracking

/**
 * Contract for a courier-specific tracking integration.
 *
 * Each implementation knows how to call a single courier's API,
 * parse the response, and return a normalised [Tracking].
 */
interface CourierClient {

    val courier: Courier

    /**
     * Fetch live tracking data from the courier's API and map it
     * into the common [Tracking] model.
     *
     * @throws TrackingException.TrackingNotFoundException if the courier does not know the tracking number
     * @throws TrackingException.TrackingUnavailableException if the courier cannot be reached or errors
     * @throws TrackingException.TrackingMalformedException if the courier's response cannot be read
     */
    suspend fun fetchTracking(trackingNumber: String): Tracking
}
