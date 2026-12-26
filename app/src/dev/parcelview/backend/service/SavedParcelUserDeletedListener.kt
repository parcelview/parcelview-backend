package dev.parcelview.backend.service

import dev.parcelview.auth.user.UserDeletedEvent
import dev.parcelview.backend.repository.SavedParcelRepository
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

@Component
class SavedParcelUserDeletedListener(
    private val repository: SavedParcelRepository,
) {
    // this is a plain function (no suspend or Dispatchers.IO) on purpose
    // so it runs in the same database transaction as the account deletion
    @EventListener
    fun onUserDeleted(event: UserDeletedEvent) {
        repository.deleteAllByUserId(event.userId)
    }
}
