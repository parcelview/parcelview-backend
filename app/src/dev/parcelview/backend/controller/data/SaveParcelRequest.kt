package dev.parcelview.backend.controller.data

data class SaveParcelRequest(val courier: String, val trackingNumber: String, val nickname: String? = null)
