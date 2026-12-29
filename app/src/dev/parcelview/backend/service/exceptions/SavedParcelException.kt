package dev.parcelview.backend.service.exceptions

import dev.parcelview.api.ApiException
import dev.parcelview.backend.entity.SavedParcel
import org.springframework.http.HttpStatus

sealed class SavedParcelException(code: String, status: HttpStatus, message: String) :
    ApiException(code, status, message) {

    class NotFound : SavedParcelException("PARCEL_NOT_FOUND", HttpStatus.NOT_FOUND, "Saved parcel not found")

    class AlreadySaved :
        SavedParcelException("PARCEL_ALREADY_SAVED", HttpStatus.CONFLICT, "This parcel is already saved")

    class InvalidNickname : SavedParcelException(
        "INVALID_NICKNAME",
        HttpStatus.BAD_REQUEST,
        "Nickname must be at most ${SavedParcel.MAX_NICKNAME_LENGTH} characters",
    )
}
