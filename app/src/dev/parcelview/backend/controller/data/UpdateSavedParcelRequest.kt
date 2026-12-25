package dev.parcelview.backend.controller.data

import kotlinx.serialization.Serializable

@Serializable
class UpdateSavedParcelRequest(val nickname: String? = null)
