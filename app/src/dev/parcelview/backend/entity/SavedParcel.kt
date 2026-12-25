package dev.parcelview.backend.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

@Entity
@Table(
    name = "saved_parcel",
    uniqueConstraints = [UniqueConstraint(columnNames = ["user_id", "courier", "tracking_number"])],
)
class SavedParcel(

    @Id
    val id: UUID = UUID.randomUUID(),

    @Column(name = "user_id", nullable = false)
    val userId: UUID,

    @Column(nullable = false)
    val courier: String,

    @Column(name = "tracking_number", nullable = false)
    val trackingNumber: String,

    @Column(length = SavedParcel.MAX_NICKNAME_LENGTH)
    var nickname: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Clock.System.now(),
) {
    companion object {
        const val MAX_NICKNAME_LENGTH = 100
    }
}
