package dev.parcelview.auth.user

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "user_identity",
    uniqueConstraints = [UniqueConstraint(columnNames = ["provider", "subject"])],
)
class UserIdentity(

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null,

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    val user: AppUser,

    // TODO: add sign in with Apple/Google and custom OIDC sign-in.
    //  no password & subject is provider's user id.
    //  only link to an existing account by email if the provider has a verified email.
    @Column(nullable = false)
    val provider: String,

    @Column(nullable = false)
    val subject: String,

    @Column
    val passwordHash: String? = null,

    @Column(nullable = false)
    val createdAt: Instant = Instant.now(),
) {
    companion object {
        const val LOCAL = "local"
        const val APPLE = "apple"
        const val GOOGLE = "google"
        const val OIDC_PREFIX = "oidc:"
    }
}
