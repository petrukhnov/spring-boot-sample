package com.petrukhnov.interview.auth

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface ApiAccountRepository : JpaRepository<ApiAccount, UUID> {
    fun findByClientId(clientId: String): ApiAccount?
}
