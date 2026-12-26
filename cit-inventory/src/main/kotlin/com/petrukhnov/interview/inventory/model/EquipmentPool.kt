package com.petrukhnov.interview.inventory.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "equipment_pool")
open class EquipmentPool {
    @field:Id
    @field:Column(nullable = false)
    open var id: UUID = UUID.randomUUID()

    @field:Column(nullable = false, unique = true, length = 150)
    open lateinit var name: String

    @field:Column(length = 500)
    open var description: String? = null

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 32)
    open var status: EquipmentPoolStatus = EquipmentPoolStatus.ACTIVE
}
