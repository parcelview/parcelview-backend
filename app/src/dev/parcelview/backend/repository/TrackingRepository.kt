package dev.parcelview.backend.repository

import dev.parcelview.backend.entity.Tracking
import java.util.UUID
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface TrackingRepository : JpaRepository<Tracking, UUID> {

    @EntityGraph(attributePaths = ["events"])
    fun findByTrackingNumberAndCourierIgnoreCase(trackingNumber: String, courier: String): Tracking?

    fun findAllByTrackingNumber(trackingNumber: String): List<Tracking>
}
