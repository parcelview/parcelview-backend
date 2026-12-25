package dev.parcelview.backend.controller.data

import kotlinx.serialization.Serializable

@Serializable
class SaveParcelRequest(val courier: String, val trackingNumber: String, val nickname: String? = null)
