package dev.parcelview.backend.repository

import dev.parcelview.backend.entity.SavedParcel
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
interface SavedParcelRepository : JpaRepository<SavedParcel, UUID> {

    fun findAllByUserIdOrderByCreatedAtDesc(userId: UUID): List<SavedParcel>

    fun findByIdAndUserId(id: UUID, userId: UUID): SavedParcel?

    fun existsByUserIdAndCourierAndTrackingNumber(userId: UUID, courier: String, trackingNumber: String): Boolean

    @Transactional
    fun deleteByIdAndUserId(id: UUID, userId: UUID): Long
}
