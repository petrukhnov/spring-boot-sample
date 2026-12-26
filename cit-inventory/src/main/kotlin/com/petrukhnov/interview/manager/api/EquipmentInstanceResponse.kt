package com.petrukhnov.interview.manager.api

import com.petrukhnov.interview.inventory.model.EquipmentStatus
import java.util.UUID

data class EquipmentInstanceResponse(
    val id: UUID,
    val poolId: UUID,
    val name: String,
    val status: EquipmentStatus,
)
