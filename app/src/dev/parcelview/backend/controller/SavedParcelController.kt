package dev.parcelview.backend.controller

import dev.parcelview.auth.security.userId
import dev.parcelview.backend.controller.data.SaveParcelRequest
import dev.parcelview.backend.controller.data.SavedParcelResponse
import dev.parcelview.backend.controller.data.UpdateSavedParcelRequest
import dev.parcelview.backend.controller.data.toResponse
import dev.parcelview.backend.service.SavedParcelService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/v1/parcels", produces = ["application/json"])
@Tag(name = "Saved parcels", description = "The signed-in user's saved parcels")
class SavedParcelController(
    private val savedParcelService: SavedParcelService,
) {
    @GetMapping
    @Operation(summary = "List saved parcels with their current tracking")
    suspend fun list(@AuthenticationPrincipal jwt: Jwt): List<SavedParcelResponse> =
        savedParcelService.list(jwt.userId()).map { it.toResponse() }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Save a parcel to the signed-in user's list")
    suspend fun save(@AuthenticationPrincipal jwt: Jwt, @RequestBody body: SaveParcelRequest): SavedParcelResponse =
        savedParcelService.save(jwt.userId(), body.courier, body.trackingNumber, body.nickname).toResponse()

    @PatchMapping("/{id}")
    @Operation(summary = "Change a saved parcel's nickname (null clears it)")
    suspend fun rename(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable id: UUID,
        @RequestBody body: UpdateSavedParcelRequest,
    ): SavedParcelResponse =
        savedParcelService.rename(jwt.userId(), id, body.nickname).toResponse()

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a parcel from the signed-in user's list")
    suspend fun delete(@AuthenticationPrincipal jwt: Jwt, @PathVariable id: UUID) =
        savedParcelService.delete(jwt.userId(), id)
}
