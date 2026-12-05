package dev.parcelview.backend.courier

import dev.parcelview.backend.courier.CourierMapping.normaliseStatus
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.entity.TrackingEvent
import dev.parcelview.backend.service.exceptions.TrackingException
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClientResponseException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Instant

abstract class AbstractCourierClient<R : Any> : CourierClient {
    protected abstract suspend fun fetchTrackingInfo(trackingNumber: String): R?

    protected abstract fun mapResponse(dto: R): Tracking

    override suspend fun fetchTracking(trackingNumber: String): Tracking = try {
        mapResponse(checkNotNull(fetchTrackingInfo(trackingNumber)) { "Empty response body" })
    } catch (e: Exception) {
        throw classify(e, trackingNumber)
    }

    private fun classify(e: Exception, trackingNumber: String): Exception = when {
        e is TrackingException || e is CancellationException -> e
        e is RestClientResponseException && e.statusCode.value() == 404 ->
            TrackingException.TrackingNotFoundException(courier, trackingNumber)
        e is RestClientResponseException || e is ResourceAccessException ->
            TrackingException.TrackingUnavailableException(courier, trackingNumber, e)
        else -> TrackingException.TrackingMalformedException(courier, trackingNumber, e)
    }

    protected fun tracking(
        trackingNumber: String,
        rawStatus: String,
        statusDetail: String?,
        estimatedDelivery: Instant?,
        lastLocation: String?,
        events: List<TrackingEvent>,
    ) = Tracking(
        trackingNumber = trackingNumber,
        courier = courier.value,
        status = normaliseStatus(rawStatus),
        statusDetail = statusDetail,
        estimatedDelivery = estimatedDelivery,
        lastLocation = lastLocation,
        lastUpdated = Clock.System.now(),
        events = events.toMutableSet(),
    )

    protected fun event(
        timestamp: Instant,
        rawStatus: String,
        eventCode: String,
        description: String?,
        location: String?,
    ) = TrackingEvent(
        timestamp = timestamp,
        status = normaliseStatus(rawStatus),
        courier = courier,
        eventCode = eventCode,
        description = description,
        location = location.orEmpty(),
    )
}
