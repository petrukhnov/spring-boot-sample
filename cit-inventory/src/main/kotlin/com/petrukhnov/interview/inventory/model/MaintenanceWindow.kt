package com.petrukhnov.interview.inventory.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "maintenance_window")
open class MaintenanceWindow {
    @field:Id
    @field:Column(nullable = false)
    open var id: UUID = UUID.randomUUID()

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "equipment_id", nullable = false)
    open lateinit var equipment: EquipmentInstance

    @field:Column(name = "starts_at", nullable = false)
    open lateinit var startsAt: Instant

    @field:Column(name = "ends_at", nullable = false)
    open lateinit var endsAt: Instant

    @field:Column(length = 500)
    open var reason: String? = null
}
