package dev.parcelview.backend.courier.impl.fedex.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/** Only the fields the adapter maps; everything else in FedEx's response is ignored. */
@Serializable
@JsonIgnoreUnknownKeys
data class FedexDTO(
    val output: Output,
) {
    @Serializable
    @JsonIgnoreUnknownKeys
    data class Output(
        val completeTrackResults: List<CompleteTrackResult>,
    ) {
        @Serializable
        @JsonIgnoreUnknownKeys
        data class CompleteTrackResult(
            val trackResults: List<TrackResult>,
            val trackingNumber: String,
        ) {
            @Serializable
            @JsonIgnoreUnknownKeys
            data class TrackResult(
                val error: Error? = null,
                val dateAndTimes: List<DateAndTime> = emptyList(),
                val latestStatusDetail: LatestStatusDetail? = null,
                val scanEvents: List<ScanEvent> = emptyList(),
            ) {
                @Serializable
                @JsonIgnoreUnknownKeys
                data class Error(
                    val code: String,
                    val message: String? = null,
                )

                @Serializable
                @JsonIgnoreUnknownKeys
                data class DateAndTime(
                    val dateTime: String,
                    val type: String,
                )

                @Serializable
                @JsonIgnoreUnknownKeys
                data class LatestStatusDetail(
                    val statusByLocale: String,
                    val ancillaryDetails: List<AncillaryDetail> = emptyList(),
                    val scanLocation: ScanLocation? = null,
                ) {
                    @Serializable
                    @JsonIgnoreUnknownKeys
                    data class AncillaryDetail(
                        val reasonDescription: String? = null,
                    )
                }

                @Serializable
                @JsonIgnoreUnknownKeys
                data class ScanEvent(
                    val date: String,
                    val derivedStatus: String,
                    val eventDescription: String? = null,
                    val eventType: String,
                    val scanLocation: ScanLocation? = null,
                )

                @Serializable
                @JsonIgnoreUnknownKeys
                data class ScanLocation(
                    val city: String? = null,
                    val stateOrProvinceCode: String? = null,
                )
            }
        }
    }
}
