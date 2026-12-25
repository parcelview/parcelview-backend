package dev.parcelview.backend.service.exceptions

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ControllerAdvice
import org.springframework.web.bind.annotation.ExceptionHandler

@ControllerAdvice
class SavedParcelExceptionHandler {

    @ExceptionHandler(SavedParcelException::class)
    fun handle(ex: SavedParcelException): ResponseEntity<ErrorResponse> {
        val status = when (ex) {
            is SavedParcelException.NotFound -> HttpStatus.NOT_FOUND
            is SavedParcelException.AlreadySaved -> HttpStatus.CONFLICT
            is SavedParcelException.InvalidNickname -> HttpStatus.BAD_REQUEST
        }
        return ResponseEntity.status(status).body(ErrorResponse(ex.message))
    }
}
