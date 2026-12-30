package dev.parcelview.backend.courier.impl.ups

import dev.parcelview.backend.config.condition.ConditionalOnNonBlankProperties
import dev.parcelview.backend.courier.AbstractCourierClient
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.CourierMapping.formatLocation
import dev.parcelview.backend.courier.CourierMapping.normaliseStatus
import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.courier.impl.ups.data.UpsDTO
import dev.parcelview.backend.courier.impl.ups.data.UpsDTO.TrackResponse.Shipment.Package.Status
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.service.exceptions.TrackingException.TrackingNotFoundException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.serialization.json.Json
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body

@Component
@ConditionalOnNonBlankProperties(
    prefix = "courier.ups",
    name = ["base-url", "oauth.token-url", "oauth.client-id", "oauth.client-secret"]
)
class UpsCourierClient(
    private val restClient: RestClient,
    private val tokenProvider: UpsOAuthTokenProvider,
    @Value("\${courier.ups.base-url}") private val baseUrl: String,
) : AbstractCourierClient<UpsDTO>() {
    override val courier: Courier
        get() = Courier.UPS

    override suspend fun fetchTrackingInfo(trackingNumber: String): UpsDTO? {
        val token = tokenProvider.getToken()

        return restClient.get()
            .uri("$baseUrl/api/track/v1/details/{trackingNumber}?locale=en_US", trackingNumber)
            .header("Authorization", "Bearer ${token.accessToken}")
            .header("transId", UUID.randomUUID().toString().replace("-", ""))
            .header("transactionSrc", "parcelview")
            .retrieve()
            .body<String>()
            ?.let { Json.decodeFromString<UpsDTO>(it) }
            ?.also { if (it.firstPackage() == null) throw TrackingNotFoundException(courier, trackingNumber) }
    }

    private fun UpsDTO.firstPackage() = trackResponse.shipment.firstOrNull()?.packages?.firstOrNull()

    override fun mapResponse(dto: UpsDTO): Tracking {
        val pkg = checkNotNull(dto.firstPackage()) { "Missing package" }
        val latest = pkg.activity.firstOrNull()

        return tracking(
            trackingNumber = pkg.trackingNumber,
            rawStatus = rawStatus(pkg.currentStatus),
            statusDetail = pkg.currentStatus?.description,
            estimatedDelivery = (pkg.deliveryDate.firstOrNull { it.type == "RDD" }
                ?: pkg.deliveryDate.firstOrNull { it.type == "SDD" })
                ?.let { parseDate(it.date) },
            lastLocation = latest?.location?.address?.let { formatLocation(it.city, it.stateProvince) },
            events = pkg.activity.map { activity ->
                event(
                    timestamp = parseTimestamp(activity),
                    rawStatus = rawStatus(activity.status),
                    eventCode = activity.status.code.orEmpty(),
                    description = activity.status.description,
                    location = activity.location?.address?.let { formatLocation(it.city, it.stateProvince) },
                )
            },
        )
    }

    private fun rawStatus(status: Status?): String {
        val texts = listOfNotNull(status?.simplifiedTextDescription, status?.description)
        texts.firstOrNull { normaliseStatus(it) != ParcelStatus.UNKNOWN }?.let { return it }
        return when (status?.type) {
            "D" -> "Delivered"
            "O" -> "Out for delivery"
            "I" -> "In transit"
            "P" -> "Picked up"
            "X" -> "Exception"
            "RS" -> "Returned to shipper"
            else -> status?.description.orEmpty()
        }
    }

    private fun parseTimestamp(activity: UpsDTO.TrackResponse.Shipment.Package.Activity): Instant {
        val date = activity.gmtDate ?: activity.date
        val time = activity.gmtTime ?: activity.time
        val dateTime = LocalDateTime.parse(date + time.filter(Char::isDigit).padStart(6, '0'), DATE_TIME_FORMAT)
        return dateTime.toInstant(ZoneOffset.UTC)
    }

    private fun parseDate(date: String): Instant =
        LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay(ZoneOffset.UTC).toInstant()

    private companion object {
        val DATE_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
    }
}
