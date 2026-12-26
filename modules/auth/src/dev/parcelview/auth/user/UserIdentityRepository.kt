package dev.parcelview.auth.user

import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository

@Repository
interface UserIdentityRepository : JpaRepository<UserIdentity, UUID> {

    fun findByProviderAndSubject(provider: String, subject: String): UserIdentity?

    @Modifying
    @Query("delete from UserIdentity i where i.user.id = :userId")
    fun deleteAllByUserId(@Param("userId") userId: UUID): Int
}
