package dev.parcelview.backend.controller.data

import dev.parcelview.backend.courier.Courier
import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "An active courier integration")
data class CourierResponse(
    @field:Schema(description = "Identifier used everywhere else in the API (paths, saved parcels, tracking)", example = "fedex")
    val id: String,
    @field:Schema(description = "Name to show people", example = "FedEx")
    val name: String,
)

fun Courier.toResponse() = CourierResponse(id = id, name = displayName)
