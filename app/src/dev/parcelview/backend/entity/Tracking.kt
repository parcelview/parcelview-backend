package dev.parcelview.backend.entity

import dev.parcelview.backend.courier.ParcelStatus
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

@Entity
@Table(
    name = "tracking",
    uniqueConstraints = [UniqueConstraint(columnNames = ["courier", "tracking_number"])],
)
data class Tracking(
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null,
    @Column(name = "tracking_number")
    val trackingNumber: String,
    val courier: String,
    @Enumerated(EnumType.STRING)
    val status: ParcelStatus,
    val statusDetail: String? = null,
    val estimatedDelivery: Instant? = null,
    val lastLocation: String? = null,
    val lastUpdated: Instant = Clock.System.now(),
    @OneToMany(mappedBy = "trackingId", cascade = [CascadeType.ALL], orphanRemoval = true, fetch = FetchType.EAGER)
    val events: MutableSet<TrackingEvent> = mutableSetOf()
) {
    override fun hashCode(): Int = id?.hashCode() ?: 0
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Tracking) return false
        return id != null && id == other.id
    }
    override fun toString(): String =
        "Tracking(id=$id, trackingNumber=$trackingNumber, courier=$courier, status=$status)"
}
