package com.petrukhnov.interview.inventory.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.util.UUID

@Entity
@Table(
    name = "equipment_instance",
    uniqueConstraints = [UniqueConstraint(name = "uk_equipment_instance_pool_name", columnNames = ["pool_id", "name"])],
)
open class EquipmentInstance {
    @field:Id
    @field:Column(nullable = false)
    open var id: UUID = UUID.randomUUID()

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "pool_id", nullable = false)
    open lateinit var pool: EquipmentPool

    @field:Column(nullable = false, length = 150)
    open lateinit var name: String

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 32)
    open var status: EquipmentStatus = EquipmentStatus.ACTIVE
}
