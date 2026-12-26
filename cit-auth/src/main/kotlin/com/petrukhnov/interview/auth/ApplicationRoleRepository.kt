package com.petrukhnov.interview.auth

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface ApplicationRoleRepository : JpaRepository<ApplicationRole, UUID> {
    fun findByName(name: String): ApplicationRole?
}
