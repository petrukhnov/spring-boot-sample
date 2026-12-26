package com.petrukhnov.interview.inventory.service

import com.petrukhnov.interview.inventory.api.EquipmentPoolResponse
import com.petrukhnov.interview.inventory.model.EquipmentPoolStatus
import com.petrukhnov.interview.inventory.model.EquipmentStatus
import com.petrukhnov.interview.inventory.repository.EquipmentInstanceRepository
import com.petrukhnov.interview.inventory.repository.EquipmentPoolRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class InventoryService(
    private val equipmentPoolRepository: EquipmentPoolRepository,
    private val equipmentInstanceRepository: EquipmentInstanceRepository,
) {
    @Transactional(readOnly = true)
    fun activePools(): List<EquipmentPoolResponse> =
        equipmentPoolRepository.findAllByStatus(EquipmentPoolStatus.ACTIVE).map { pool ->
            EquipmentPoolResponse(
                id = pool.id,
                name = pool.name,
                description = pool.description,
                activeInventoryCount = equipmentInstanceRepository.countAllByPool_IdAndStatus(
                    pool.id,
                    EquipmentStatus.ACTIVE,
                ),
            )
        }
}
