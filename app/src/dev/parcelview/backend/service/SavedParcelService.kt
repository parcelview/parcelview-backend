package dev.parcelview.backend.service

import dev.parcelview.backend.entity.SavedParcel
import dev.parcelview.backend.repository.SavedParcelRepository
import dev.parcelview.backend.service.exceptions.SavedParcelException
import dev.parcelview.backend.service.data.TrackedSavedParcel
import dev.parcelview.backend.service.exceptions.TrackingException
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service

@Service
class SavedParcelService(
    private val repository: SavedParcelRepository,
    private val trackingService: TrackingService,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    suspend fun save(userId: UUID, courier: String, trackingNumber: String, nickname: String?): TrackedSavedParcel {
        val normalisedCourier = courier.trim().lowercase()
        val normalisedNumber = trackingNumber.trim()
        val cleanNickname = cleanNickname(nickname)

        val alreadySaved = withContext(Dispatchers.IO) {
            repository.existsByUserIdAndCourierAndTrackingNumber(userId, normalisedCourier, normalisedNumber)
        }
        if (alreadySaved) {
            throw SavedParcelException.AlreadySaved()
        }

        val tracking = trackingService.getTracking(normalisedNumber, normalisedCourier)

        val parcel = withContext(Dispatchers.IO) {
            try {
                repository.saveAndFlush(
                    SavedParcel(
                        userId = userId,
                        courier = normalisedCourier,
                        trackingNumber = normalisedNumber,
                        nickname = cleanNickname,
                    ),
                )
            } catch (_: DataIntegrityViolationException) {
                throw SavedParcelException.AlreadySaved()
            }
        }
        return TrackedSavedParcel(parcel, tracking, trackingError = null)
    }

    suspend fun list(userId: UUID): List<TrackedSavedParcel> {
        val parcels = withContext(Dispatchers.IO) { repository.findAllByUserIdOrderByCreatedAtDesc(userId) }
        val fetchLimit = Semaphore(MAX_CONCURRENT_TRACKING_FETCHES)
        return coroutineScope {
            parcels.map { parcel -> async { fetchLimit.withPermit { withTracking(parcel) } } }.awaitAll()
        }
    }

    suspend fun rename(userId: UUID, id: UUID, nickname: String?): TrackedSavedParcel {
        val cleanNickname = cleanNickname(nickname)
        val parcel = withContext(Dispatchers.IO) {
            val parcel = repository.findByIdAndUserId(id, userId) ?: throw SavedParcelException.NotFound()
            parcel.nickname = cleanNickname
            repository.save(parcel)
        }
        return withTracking(parcel)
    }

    suspend fun delete(userId: UUID, id: UUID) {
        val deleted = withContext(Dispatchers.IO) { repository.deleteByIdAndUserId(id, userId) }
        if (deleted == 0L) {
            throw SavedParcelException.NotFound()
        }
    }

    private suspend fun withTracking(parcel: SavedParcel): TrackedSavedParcel =
        try {
            TrackedSavedParcel(parcel, trackingService.getTracking(parcel.trackingNumber, parcel.courier), null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TrackingException) {
            TrackedSavedParcel(parcel, tracking = null, trackingError = e.message)
        } catch (e: Exception) {
            log.error("Unexpected error fetching tracking for saved parcel {} ({})", parcel.id, parcel.courier, e)
            TrackedSavedParcel(parcel, tracking = null, trackingError = UNEXPECTED_TRACKING_ERROR)
        }

    private fun cleanNickname(nickname: String?): String? {
        val trimmed = nickname?.trim()
        if (trimmed.isNullOrEmpty()) {
            return null
        }
        if (trimmed.length > SavedParcel.MAX_NICKNAME_LENGTH) {
            throw SavedParcelException.InvalidNickname()
        }
        return trimmed
    }

    companion object {
        const val MAX_CONCURRENT_TRACKING_FETCHES = 8
        const val UNEXPECTED_TRACKING_ERROR = "Tracking is temporarily unavailable"
    }
}
