package dev.parcelview.backend.service

import com.google.common.truth.Truth.assertThat
import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.ParcelStatus
import dev.parcelview.backend.entity.SavedParcel
import dev.parcelview.backend.entity.Tracking
import dev.parcelview.backend.repository.SavedParcelRepository
import dev.parcelview.backend.service.exceptions.SavedParcelException
import dev.parcelview.backend.service.exceptions.TrackingException
import io.mockk.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.dao.DataIntegrityViolationException
import java.util.*
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds

class SavedParcelServiceTest {

    private val repository = mockk<SavedParcelRepository>()
    private val trackingService = mockk<TrackingService>()
    private val service = SavedParcelService(repository, trackingService)

    private val alice = UUID.randomUUID()
    private val bob = UUID.randomUUID()

    private fun tracking(number: String = "1Z999") =
        Tracking(trackingNumber = number, courier = "ups", status = ParcelStatus.IN_TRANSIT)

    private fun saved(id: UUID = UUID.randomUUID(), userId: UUID = alice, number: String = "1Z999", nickname: String? = null) =
        SavedParcel(id = id, userId = userId, courier = "ups", trackingNumber = number, nickname = nickname)

    @Nested
    inner class Save {
        @Test
        fun `normalises courier and number, checks the parcel exists, then saves`() = runTest {
            val captured = slot<SavedParcel>()
            every { repository.existsByUserIdAndCourierAndTrackingNumber(alice, "ups", "1Z999") } returns false
            coEvery { trackingService.getTracking("1Z999", "ups") } returns tracking()
            every { repository.saveAndFlush(capture(captured)) } answers { firstArg() }

            val result = service.save(alice, " UPS ", " 1Z999 ", "  Birthday gift ")

            assertThat(captured.captured.userId).isEqualTo(alice)
            assertThat(captured.captured.courier).isEqualTo("ups")
            assertThat(captured.captured.trackingNumber).isEqualTo("1Z999")
            assertThat(captured.captured.nickname).isEqualTo("Birthday gift")
            assertThat(result.tracking).isNotNull()
        }

        @Test
        fun `an unknown tracking number is not saved`() = runTest {
            every { repository.existsByUserIdAndCourierAndTrackingNumber(any(), any(), any()) } returns false
            coEvery { trackingService.getTracking(any(), any()) } throws
                TrackingException.TrackingNotFoundException(Courier.UPS, "nope")

            assertThrows<TrackingException.TrackingNotFoundException> { service.save(alice, "ups", "nope", null) }
        }

        @Test
        fun `saving the same parcel twice is a conflict, without calling the courier again`() = runTest {
            every { repository.existsByUserIdAndCourierAndTrackingNumber(alice, "ups", "1Z999") } returns true

            assertThrows<SavedParcelException.AlreadySaved> { service.save(alice, "ups", "1Z999", null) }

            coVerify(exactly = 0) { trackingService.getTracking(any(), any()) }
        }

        @Test
        fun `a concurrent duplicate caught by the unique constraint is still a conflict`() = runTest {
            every { repository.existsByUserIdAndCourierAndTrackingNumber(any(), any(), any()) } returns false
            coEvery { trackingService.getTracking(any(), any()) } returns tracking()
            every { repository.saveAndFlush(any()) } throws DataIntegrityViolationException("duplicate")

            assertThrows<SavedParcelException.AlreadySaved> { service.save(alice, "ups", "1Z999", null) }
        }

        @Test
        fun `blank nickname is stored as null and an overlong one is rejected`() = runTest {
            val captured = slot<SavedParcel>()
            every { repository.existsByUserIdAndCourierAndTrackingNumber(any(), any(), any()) } returns false
            coEvery { trackingService.getTracking(any(), any()) } returns tracking()
            every { repository.saveAndFlush(capture(captured)) } answers { firstArg() }

            service.save(alice, "ups", "1Z999", "   ")
            assertThat(captured.captured.nickname).isNull()

            assertThrows<SavedParcelException.InvalidNickname> {
                service.save(alice, "ups", "1Z999", "x".repeat(SavedParcel.MAX_NICKNAME_LENGTH + 1))
            }
        }
    }

    @Nested
    inner class List {
        @Test
        fun `one courier failing does not fail the whole list`() = runTest {
            every { repository.findAllByUserIdOrderByCreatedAtDesc(alice) } returns
                listOf(saved(number = "OK1"), saved(number = "DOWN1"))
            coEvery { trackingService.getTracking("OK1", "ups") } returns tracking("OK1")
            coEvery { trackingService.getTracking("DOWN1", "ups") } throws
                TrackingException.TrackingUnavailableException(Courier.UPS, "DOWN1", RuntimeException("timeout"))

            val results = service.list(alice)

            assertThat(results.map { it.parcel.trackingNumber }).containsExactly("OK1", "DOWN1").inOrder()
            assertThat(results[0].tracking).isNotNull()
            assertThat(results[1].tracking).isNull()
            assertThat(results[1].trackingError).isNotNull()
        }

        @Test
        fun `an unexpected error on one parcel becomes a tracking error instead of failing the list`() = runTest {
            every { repository.findAllByUserIdOrderByCreatedAtDesc(alice) } returns
                listOf(saved(number = "OK1"), saved(number = "BROKEN1"))
            coEvery { trackingService.getTracking("OK1", "ups") } returns tracking("OK1")
            coEvery { trackingService.getTracking("BROKEN1", "ups") } throws DataIntegrityViolationException("duplicate key")

            val results = service.list(alice)

            assertThat(results[0].tracking).isNotNull()
            assertThat(results[1].tracking).isNull()
            assertThat(results[1].trackingError).isEqualTo(SavedParcelService.UNEXPECTED_TRACKING_ERROR)
        }

        @Test
        fun `fetches tracking for many parcels with limited concurrency`() = runTest {
            val parcels = (1..30).map { saved(number = "N$it") }
            every { repository.findAllByUserIdOrderByCreatedAtDesc(alice) } returns parcels
            val inFlight = AtomicInteger()
            val maxInFlight = AtomicInteger()
            coEvery { trackingService.getTracking(any(), any()) } coAnswers {
                maxInFlight.accumulateAndGet(inFlight.incrementAndGet(), ::maxOf)
                delay(100.milliseconds)
                inFlight.decrementAndGet()
                tracking(firstArg())
            }

            val results = service.list(alice)

            assertThat(results).hasSize(30)
            assertThat(maxInFlight.get()).isEqualTo(SavedParcelService.MAX_CONCURRENT_TRACKING_FETCHES)
        }
    }

    @Nested
    inner class Ownership {
        @Test
        fun `renaming another user's parcel looks exactly like it does not exist`() = runTest {
            val bobsParcelId = UUID.randomUUID()
            saved(id = bobsParcelId, userId = bob)
            every { repository.findByIdAndUserId(bobsParcelId, alice) } returns null

            assertThrows<SavedParcelException.NotFound> { service.rename(alice, bobsParcelId, "mine now") }
        }

        @Test
        fun `deleting another user's parcel looks exactly like it does not exist`() = runTest {
            val bobsParcelId = UUID.randomUUID()
            saved(id = bobsParcelId, userId = bob)
            every { repository.deleteByIdAndUserId(bobsParcelId, alice) } returns 0

            assertThrows<SavedParcelException.NotFound> { service.delete(alice, bobsParcelId) }
        }

        @Test
        fun `owner can rename their parcel`() = runTest {
            val parcelId = UUID.randomUUID()
            val parcel = saved(id = parcelId, nickname = "old")
            every { repository.findByIdAndUserId(parcelId, alice) } returns parcel
            every { repository.save(parcel) } returns parcel
            coEvery { trackingService.getTracking(any(), any()) } returns tracking()

            val result = service.rename(alice, parcelId, "new")

            assertThat(result.parcel.nickname).isEqualTo("new")
        }
    }
}
