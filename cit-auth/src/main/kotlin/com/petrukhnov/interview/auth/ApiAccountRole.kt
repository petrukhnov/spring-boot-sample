package com.petrukhnov.interview.auth

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "api_account_role",
    uniqueConstraints = [UniqueConstraint(name = "uk_api_account_role_pair", columnNames = ["account_id", "role_id"])],
)
open class ApiAccountRole {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    open var id: Long? = null

    @field:Column(name = "account_id", nullable = false)
    open lateinit var accountId: UUID

    @field:Column(name = "role_id", nullable = false)
    open lateinit var roleId: UUID
}
