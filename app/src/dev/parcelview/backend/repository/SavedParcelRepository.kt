package dev.parcelview.backend.repository

import dev.parcelview.backend.entity.SavedParcel
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
interface SavedParcelRepository : JpaRepository<SavedParcel, UUID> {

    fun findAllByUserIdOrderByCreatedAtDesc(userId: UUID): List<SavedParcel>

    fun findByIdAndUserId(id: UUID, userId: UUID): SavedParcel?

    fun existsByUserIdAndCourierAndTrackingNumber(userId: UUID, courier: String, trackingNumber: String): Boolean

    @Transactional
    fun deleteByIdAndUserId(id: UUID, userId: UUID): Long

    @Modifying
    @Query("delete from SavedParcel p where p.userId = :userId")
    fun deleteAllByUserId(@Param("userId") userId: UUID): Int
}
