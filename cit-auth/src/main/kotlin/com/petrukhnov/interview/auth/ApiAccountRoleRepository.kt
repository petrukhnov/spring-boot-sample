package com.petrukhnov.interview.auth

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface ApiAccountRoleRepository : JpaRepository<ApiAccountRole, Long> {
    fun countByRoleId(roleId: UUID): Long
    fun findAllByAccountId(accountId: UUID): List<ApiAccountRole>
}
