package com.petrukhnov.interview.inventory.repository

import com.petrukhnov.interview.inventory.model.MaintenanceWindow

import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.UUID

interface MaintenanceWindowRepository : JpaRepository<MaintenanceWindow, UUID> {
    fun findAllByEquipment_IdInAndStartsAtLessThanAndEndsAtGreaterThan(
        equipmentIds: Collection<UUID>,
        endsAt: Instant,
        startsAt: Instant,
    ): List<MaintenanceWindow>
}
