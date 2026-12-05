package dev.parcelview.backend.courier.impl.fedex.data

import kotlinx.serialization.Serializable

/** Only the fields the adapter maps; everything else in FedEx's response is ignored. */
@Serializable
data class FedexDTO(
    val output: Output,
) {
    @Serializable
    data class Output(
        val completeTrackResults: List<CompleteTrackResult>,
    ) {
        @Serializable
        data class CompleteTrackResult(
            val trackResults: List<TrackResult>,
            val trackingNumber: String,
        ) {
            @Serializable
            data class TrackResult(
                val error: Error? = null,
                val dateAndTimes: List<DateAndTime> = emptyList(),
                val latestStatusDetail: LatestStatusDetail? = null,
                val scanEvents: List<ScanEvent> = emptyList(),
            ) {
                @Serializable
                data class Error(
                    val code: String,
                    val message: String? = null,
                )

                @Serializable
                data class DateAndTime(
                    val dateTime: String,
                    val type: String,
                )

                @Serializable
                data class LatestStatusDetail(
                    val statusByLocale: String,
                    val ancillaryDetails: List<AncillaryDetail> = emptyList(),
                    val scanLocation: ScanLocation? = null,
                ) {
                    @Serializable
                    data class AncillaryDetail(
                        val reasonDescription: String? = null,
                    )
                }

                @Serializable
                data class ScanEvent(
                    val date: String,
                    val derivedStatus: String,
                    val eventDescription: String? = null,
                    val eventType: String,
                    val scanLocation: ScanLocation? = null,
                )

                @Serializable
                data class ScanLocation(
                    val city: String? = null,
                    val stateOrProvinceCode: String? = null,
                )
            }
        }
    }
}
