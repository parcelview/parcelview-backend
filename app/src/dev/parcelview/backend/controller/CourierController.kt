package dev.parcelview.backend.controller

import dev.parcelview.backend.controller.data.CourierDetectionResponse
import dev.parcelview.backend.controller.data.SupportedCouriersResponse
import dev.parcelview.backend.controller.data.toResponse
import dev.parcelview.backend.courier.CourierClientRegistry
import dev.parcelview.backend.courier.CourierDetector
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.ExampleObject
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/v1/couriers")
@Tag(name = "Couriers", description = "Discover which courier integrations are currently active")
class CourierController(
    private val registry: CourierClientRegistry,
    private val detector: CourierDetector,
) {

    @GetMapping
    @Operation(
        summary = "List active couriers",
        description = "Returns the couriers that are currently configured and available for tracking, ordered by id. " +
                "Use `id` in API calls and `name` when showing a courier to people. " +
                "A courier is only active if its corresponding environment variables were populated at startup " +
                "(e.g. FEDEX_CLIENT_ID and/or FEDEX_CLIENT_SECRET for FedEx). " +
                "Couriers with missing or blank environment variables are skipped and will not appear here.",
        responses = [
            ApiResponse(
                responseCode = "200",
                description = "Successfully retrieved active couriers",
                content = [Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = SupportedCouriersResponse::class),
                    examples = [
                        ExampleObject(
                            name = "Multiple couriers active",
                            value = """{"couriers": [{"id": "fedex", "name": "FedEx"}, {"id": "ups", "name": "UPS"}, {"id": "usps", "name": "USPS"}]}"""
                        ),
                        ExampleObject(
                            name = "One courier active",
                            value = """{"couriers": [{"id": "fedex", "name": "FedEx"}]}"""
                        ),
                        ExampleObject(
                            name = "No couriers active",
                            value = """{"couriers": []}"""
                        ),
                    ]
                )]
            )
        ]
    )
    fun getSupportedCouriers(): SupportedCouriersResponse =
        SupportedCouriersResponse(couriers = registry.supportedCouriers().map { it.toResponse() })

    @GetMapping("/detect")
    @Operation(
        summary = "Detect couriers from a tracking number",
        description = "Returns the active couriers whose tracking-number format matches, most likely first. " +
                "Spaces and dashes are ignored and letters are case-insensitive. " +
                "An empty list means no active courier's format matches; the user should pick one manually. " +
                "More than one candidate means the format is shared (e.g. 20-digit numbers), so let the user confirm.",
        responses = [
            ApiResponse(
                responseCode = "200",
                description = "Matching couriers, possibly none",
                content = [Content(
                    mediaType = "application/json",
                    schema = Schema(implementation = CourierDetectionResponse::class),
                    examples = [
                        ExampleObject(
                            name = "One match",
                            value = """{"candidates": [{"id": "ups", "name": "UPS"}]}"""
                        ),
                        ExampleObject(
                            name = "Ambiguous",
                            value = """{"candidates": [{"id": "usps", "name": "USPS"}, {"id": "fedex", "name": "FedEx"}]}"""
                        ),
                        ExampleObject(
                            name = "No match",
                            value = """{"candidates": []}"""
                        ),
                    ]
                )]
            )
        ]
    )
    fun detect(@RequestParam trackingNumber: String): CourierDetectionResponse =
        CourierDetectionResponse(candidates = detector.detect(trackingNumber).map { it.toResponse() })
}
