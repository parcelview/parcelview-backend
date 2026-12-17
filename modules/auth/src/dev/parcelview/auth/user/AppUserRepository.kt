package dev.parcelview.auth.user

import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository

@Repository
interface AppUserRepository : JpaRepository<AppUser, UUID> {

    fun findByEmail(email: String): AppUser?

    fun existsByEmail(email: String): Boolean
}
