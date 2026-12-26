package com.petrukhnov.interview.inventory.repository

import com.petrukhnov.interview.inventory.model.EquipmentInstance
import com.petrukhnov.interview.inventory.model.EquipmentStatus

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface EquipmentInstanceRepository : JpaRepository<EquipmentInstance, UUID> {
    fun findAllByPool_IdAndStatus(poolId: UUID, status: EquipmentStatus): List<EquipmentInstance>

    fun existsByPool_IdAndName(poolId: UUID, name: String): Boolean

    fun countAllByPool_IdAndStatus(poolId: UUID, status: EquipmentStatus): Long
}
