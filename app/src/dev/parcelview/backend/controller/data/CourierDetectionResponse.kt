package dev.parcelview.backend.controller.data

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "Active couriers whose tracking-number format matches, most likely first")
data class CourierDetectionResponse(
    val candidates: List<CourierResponse>,
)
