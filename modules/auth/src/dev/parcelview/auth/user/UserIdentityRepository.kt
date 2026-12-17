package dev.parcelview.auth.user

import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface UserIdentityRepository : JpaRepository<UserIdentity, UUID> {

    fun findByProviderAndSubject(provider: String, subject: String): UserIdentity?
}
