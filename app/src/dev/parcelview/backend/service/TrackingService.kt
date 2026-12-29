package dev.parcelview.backend.service

import dev.parcelview.backend.courier.CourierClient
import dev.parcelview.backend.courier.CourierClientRegistry
import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.entity.TrackingEvent
import dev.parcelview.backend.repository.TrackingRepository
import dev.parcelview.backend.service.exceptions.TrackingException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.springframework.stereotype.Service

@Service
class TrackingService(
    private val trackingRepository: TrackingRepository,
    private val courierClientRegistry: CourierClientRegistry,
) {

    suspend fun getTracking(trackingNumber: String, courier: String): Tracking = withContext(Dispatchers.IO) {
        val client = getClient(courier)
        val cachedParcel = trackingRepository.findByTrackingNumberAndCourier(trackingNumber, client.courier.id)

        if (cachedParcel != null && (cachedParcel.status == ParcelStatus.DELIVERED || cachedParcel.lastUpdated > Instant.now().minus(CACHE_FRESHNESS))
        ) {
            return@withContext cachedParcel.copy(
                events = cachedParcel.events.sortedByDescending { it.timestamp }.toMutableSet()
            )
        }

        val incomingParcel = client.fetchTracking(trackingNumber)
        val parcelToSave = incomingParcel.copy(
            id = cachedParcel?.id, events = mergeEvents(cachedParcel?.events, incomingParcel.events)
        )

        val savedParcel = trackingRepository.save(parcelToSave)
        val eventsWithParentId = savedParcel.events.map { it.copy(trackingId = savedParcel.id) }.toMutableSet()

        return@withContext trackingRepository.save(savedParcel.copy(events = eventsWithParentId))
    }

    private fun getClient(courier: String): CourierClient =
        courierClientRegistry.getCourier(courier) ?: throw TrackingException.CourierNotFoundException(
            courier = courier,
            supportedCouriers = courierClientRegistry.supportedCouriers().map { it.id }
        )

    private fun mergeEvents(
        cached: Collection<TrackingEvent>?,
        incoming: Collection<TrackingEvent>?,
    ) = buildSet {
        val existingByKey = cached?.associateBy { it.timestamp } ?: emptyMap()

        incoming?.forEach { event ->
            val cachedEvent = existingByKey[event.timestamp]
            add(event.copy(id = cachedEvent?.id))
        }
    }.toMutableSet()

    companion object {
        val CACHE_FRESHNESS: Duration = Duration.ofHours(1)
    }
}
