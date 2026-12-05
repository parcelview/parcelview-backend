package dev.parcelview.backend.courier.impl.ontrac

import dev.parcelview.backend.config.condition.ConditionalOnNonBlankProperties
import dev.parcelview.backend.courier.AbstractCourierClient
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.CourierMapping.formatLocation
import dev.parcelview.backend.courier.impl.ontrac.data.OnTracDTO
import dev.parcelview.backend.entity.Tracking
import kotlin.time.Instant
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

@Component
@ConditionalOnNonBlankProperties(
    prefix = "courier.ontrac",
    name = ["base-url"],
)
class OnTracCourierClient(
    private val restClient: RestClient,
    @Value("\${courier.ontrac.base-url}") private val baseUrl: String,
) : AbstractCourierClient<OnTracDTO>() {
    override val courier: Courier
        get() = Courier.ONTRAC

    override suspend fun fetchTrackingInfo(trackingNumber: String): OnTracDTO? =
        restClient.get()
            .uri("$baseUrl/PackageServices/tracking/{trackingNumber}", trackingNumber)
            .retrieve()
            .body<OnTracDTO>()

    override fun mapResponse(dto: OnTracDTO): Tracking {
        val response = dto.packages.first()

        return tracking(
            trackingNumber = response.tracking,
            rawStatus = response.events.first().eventShortDescription,
            statusDetail = response.events.first().eventLongDescription,
            estimatedDelivery = Instant.parse(response.utcExpectedDeliveryDateTime),
            lastLocation = response.events.firstOrNull()?.let { formatLocation(it.city, it.state) },
            events = response.events.map { event ->
                event(
                    timestamp = Instant.parse(event.utcEventDateTime),
                    rawStatus = event.status,
                    eventCode = event.eventCode,
                    description = event.eventLongDescription,
                    location = formatLocation(event.city, event.state),
                )
            },
        )
    }
}
