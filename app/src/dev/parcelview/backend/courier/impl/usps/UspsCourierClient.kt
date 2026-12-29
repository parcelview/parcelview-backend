package dev.parcelview.backend.courier.impl.usps

import dev.parcelview.backend.config.condition.ConditionalOnNonBlankProperties
import dev.parcelview.backend.courier.AbstractCourierClient
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.CourierMapping.formatLocation
import dev.parcelview.backend.courier.impl.usps.data.UspsDTO
import dev.parcelview.backend.courier.impl.usps.data.UspsTrackingRequestDTO
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.service.exceptions.TrackingException.TrackingNotFoundException
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.time.Instant
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

@Component
@ConditionalOnNonBlankProperties(
    prefix = "courier.usps",
    name = ["base-url", "oauth.token-url", "oauth.client-id", "oauth.client-secret"]
)
class UspsCourierClient(
    private val restClient: RestClient,
    private val tokenProvider: UspsOAuthTokenProvider,
    @Value("\${courier.usps.base-url}") private val baseUrl: String,
) : AbstractCourierClient<UspsDTO>() {
    override val courier: Courier
        get() = Courier.USPS

    override suspend fun fetchTrackingInfo(trackingNumber: String): UspsDTO? {
        val token = tokenProvider.getToken()

        return restClient.post()
            .uri("$baseUrl/tracking/v3r2/tracking")
            .body(listOf(UspsTrackingRequestDTO(trackingNumber = trackingNumber)))
            .header("Authorization", "Bearer ${token.accessToken}")
            .retrieve()
            .body<UspsDTO>()
            ?.also { if (it.isEmpty()) throw TrackingNotFoundException(courier, trackingNumber) }
    }

    override fun mapResponse(dto: UspsDTO): Tracking {
        val response = dto.first()

        return tracking(
            trackingNumber = response.trackingNumber,
            rawStatus = response.statusCategory,
            statusDetail = response.statusSummary,
            estimatedDelivery = response.deliveryDateExpectation?.let { parseDate(it.predictedDeliveryDate) },
            lastLocation = response.trackingEvents.firstOrNull()?.let { formatLocation(it.eventCity, it.eventState) },
            events = response.trackingEvents.map { event ->
                event(
                    timestamp = Instant.parse(event.eventTimestamp),
                    rawStatus = event.eventType,
                    eventCode = event.eventCode,
                    description = event.eventType,
                    location = formatLocation(event.eventCity, event.eventState),
                )
            },
        )
    }

    // USPS gives a delivery date, not a time, so use the start of that day in UTC.
    private fun parseDate(date: String): Instant =
        Instant.fromEpochSeconds(LocalDate.parse(date.take(10)).atStartOfDay(ZoneOffset.UTC).toEpochSecond())
}
