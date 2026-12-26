package dev.parcelview.backend.service

import dev.parcelview.auth.user.UserDeletedEvent
import dev.parcelview.backend.repository.SavedParcelRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.util.UUID
import org.junit.jupiter.api.Test

class SavedParcelUserDeletedListenerTest {

    private val repository = mockk<SavedParcelRepository>()
    private val listener = SavedParcelUserDeletedListener(repository)

    @Test
    fun `deletes every saved parcel of the deleted user`() {
        val userId = UUID.randomUUID()
        every { repository.deleteAllByUserId(userId) } returns 3

        listener.onUserDeleted(UserDeletedEvent(userId))

        verify(exactly = 1) { repository.deleteAllByUserId(userId) }
    }
}
