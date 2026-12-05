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
     * @throws CourierFetchException if the remote call fails
     */
    suspend fun fetchTracking(trackingNumber: String): Tracking
}
