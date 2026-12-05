package dev.parcelview.backend.entity

import dev.parcelview.backend.courier.Courier
import dev.parcelview.backend.courier.ParcelStatus
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID
import kotlin.time.Instant

@Entity
@Table(name = "tracking_event")
data class TrackingEvent(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null,
    val timestamp: Instant,
    @Enumerated(EnumType.STRING)
    val courier: Courier,
    @Enumerated(EnumType.STRING)
    val status: ParcelStatus,
    val description: String? = null,
    val location: String? = null,
    val eventCode: String,
    @Column(name = "tracking_id")
    var trackingId: UUID? = null
) {
    override fun hashCode(): Int = id?.hashCode() ?: 0
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TrackingEvent) return false
        return id != null && id == other.id
    }

    override fun toString(): String =
        "TrackingEvent(id=$id, timestamp=$timestamp, status=$status)"
}
