package dev.parcelview.backend.controller.data

import io.swagger.v3.oas.annotations.media.Schema

@Schema(description = "Response containing the set of active courier integrations")
data class SupportedCouriersResponse(
    @Schema(
        description = "Lowercase courier identifiers for all currently active integrations",
        example = """["fedex", "ups"]"""
    )
    val couriers: Set<String>
)
