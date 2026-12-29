package dev.parcelview.backend.controller.data

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "The currently active courier integrations, ordered by id")
data class SupportedCouriersResponse(
    val couriers: List<CourierResponse>,
)
