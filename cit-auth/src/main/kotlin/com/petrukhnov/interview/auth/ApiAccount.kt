package com.petrukhnov.interview.auth

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "api_account")
open class ApiAccount {
    @field:Id
    @field:Column(nullable = false)
    open lateinit var id: UUID

    @field:Column(name = "client_id", nullable = false, unique = true, length = 100)
    open lateinit var clientId: String

    @field:Column(name = "secret_hash", nullable = false, length = 100)
    open lateinit var secretHash: String

    @field:Column(nullable = false)
    open var enabled: Boolean = true
}
