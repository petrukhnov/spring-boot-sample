package com.petrukhnov.interview.inventory.repository

import com.petrukhnov.interview.inventory.model.EquipmentPool
import com.petrukhnov.interview.inventory.model.EquipmentPoolStatus

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface EquipmentPoolRepository : JpaRepository<EquipmentPool, UUID> {
    fun findAllByStatus(status: EquipmentPoolStatus): List<EquipmentPool>

    fun existsByName(name: String): Boolean

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select pool from EquipmentPool pool where pool.id = :poolId")
    fun findByIdForUpdate(@Param("poolId") poolId: UUID): EquipmentPool?
}
