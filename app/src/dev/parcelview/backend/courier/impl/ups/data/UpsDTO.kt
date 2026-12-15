package dev.parcelview.backend.courier.impl.ups.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

@Serializable
@JsonIgnoreUnknownKeys
data class UpsDTO(
    val trackResponse: TrackResponse,
) {
    @Serializable
    @JsonIgnoreUnknownKeys
    data class TrackResponse(
        val shipment: List<Shipment>,
    ) {
        @Serializable
        @JsonIgnoreUnknownKeys
        data class Shipment(
            @SerialName("package") val packages: List<Package> = emptyList(),
            val warnings: List<Warning> = emptyList(),
        ) {
            @Serializable
            @JsonIgnoreUnknownKeys
            data class Warning(
                val code: String,
                val message: String? = null,
            )

            @Serializable
            @JsonIgnoreUnknownKeys
            data class Package(
                val trackingNumber: String,
                val currentStatus: Status? = null,
                val deliveryDate: List<DeliveryDate> = emptyList(),
                val activity: List<Activity> = emptyList(),
            ) {
                @Serializable
                @JsonIgnoreUnknownKeys
                data class Status(
                    val type: String? = null,
                    val code: String? = null,
                    val description: String? = null,
                    val simplifiedTextDescription: String? = null,
                )

                @Serializable
                @JsonIgnoreUnknownKeys
                data class DeliveryDate(
                    val type: String,
                    val date: String,
                )

                @Serializable
                @JsonIgnoreUnknownKeys
                data class Activity(
                    val location: Location? = null,
                    val status: Status,
                    val date: String,
                    val time: String,
                    val gmtDate: String? = null,
                    val gmtTime: String? = null,
                ) {
                    @Serializable
                    @JsonIgnoreUnknownKeys
                    data class Location(
                        val address: Address? = null,
                    ) {
                        @Serializable
                        @JsonIgnoreUnknownKeys
                        data class Address(
                            val city: String? = null,
                            val stateProvince: String? = null,
                        )
                    }
                }
            }
        }
    }
}
