package dev.parcelview.backend.courier.impl.fedex

import dev.parcelview.backend.config.condition.ConditionalOnNonBlankProperties
import dev.parcelview.backend.courier.AbstractCourierClient
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.CourierMapping.formatLocation
import dev.parcelview.backend.courier.impl.fedex.data.FedexDTO
import dev.parcelview.backend.courier.impl.fedex.data.FedexTrackingRequestDTO
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.service.exceptions.TrackingException.TrackingNotFoundException
import dev.parcelview.backend.service.exceptions.TrackingException.TrackingUnavailableException
import java.time.Instant
import java.time.format.DateTimeParseException
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

@Component
@ConditionalOnNonBlankProperties(
    prefix = "courier.fedex",
    name = ["base-url", "oauth.token-url", "oauth.client-id", "oauth.client-secret"]
)
class FedexCourierClient(
    private val restClient: RestClient,
    private val tokenProvider: FedexOAuthClientProvider,
    @Value("\${courier.fedex.base-url}") private val baseUrl: String,
) : AbstractCourierClient<FedexDTO>() {
    override val courier: Courier
        get() = Courier.FEDEX

    override suspend fun fetchTrackingInfo(trackingNumber: String): FedexDTO? {
        val token = tokenProvider.getToken()

        return restClient.post()
            .uri("$baseUrl/track/v1/trackingnumbers")
            .body(FedexTrackingRequestDTO.fromTrackingNumber(trackingNumber))
            .header("Authorization", "Bearer ${token.accessToken}")
            .retrieve()
            .body<FedexDTO>()
            ?.also { failOnError(it, trackingNumber) }
    }

    // FedEx reports an unknown tracking number as an error inside a 200 response.
    private fun failOnError(dto: FedexDTO, trackingNumber: String) {
        val error = dto.output.completeTrackResults.firstOrNull()?.trackResults?.firstOrNull()?.error ?: return
        throw if (error.code.endsWith("NOTFOUND")) {
            TrackingNotFoundException(courier, trackingNumber)
        } else {
            TrackingUnavailableException(courier, trackingNumber, IllegalStateException("${error.code}: ${error.message}"))
        }
    }

    override fun mapResponse(dto: FedexDTO): Tracking {
        val result = dto.output.completeTrackResults.first()
        val track = result.trackResults.first()
        val latest = checkNotNull(track.latestStatusDetail) { "Missing latest status" }

        return tracking(
            trackingNumber = result.trackingNumber,
            rawStatus = latest.statusByLocale,
            statusDetail = latest.ancillaryDetails.firstOrNull()?.reasonDescription,
            estimatedDelivery = track.dateAndTimes.firstOrNull { it.type == "ESTIMATED_DELIVERY" }
                ?.let { Instant.parse(it.dateTime) },
            lastLocation = latest.scanLocation?.let { formatLocation(it.city, it.stateOrProvinceCode) },
            events = track.scanEvents.map { event ->
                event(
                    timestamp = parseScanDate(event.date),
                    rawStatus = event.derivedStatus,
                    eventCode = event.eventType,
                    description = event.eventDescription,
                    location = formatLocation(event.scanLocation?.city, event.scanLocation?.stateOrProvinceCode),
                )
            },
        )
    }

    private fun parseScanDate(date: String): Instant =
        try {
            Instant.parse(date)
        } catch (_: DateTimeParseException) {
            Instant.parse(date + "Z")
        }
}
