package dev.parcelview.backend.service.exceptions

import dev.parcelview.backend.entity.SavedParcel

sealed class SavedParcelException(message: String) : RuntimeException(message) {

    class NotFound : SavedParcelException("Saved parcel not found")

    class AlreadySaved : SavedParcelException("This parcel is already saved")

    class InvalidNickname :
        SavedParcelException("Nickname must be at most ${SavedParcel.MAX_NICKNAME_LENGTH} characters")
}
