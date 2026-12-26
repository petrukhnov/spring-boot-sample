package com.petrukhnov.interview.auth

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "application_role")
open class ApplicationRole {
    @field:Id
    @field:Column(nullable = false)
    open lateinit var id: UUID

    @field:Column(nullable = false, unique = true, length = 64)
    open lateinit var name: String
}
