package com.petrukhnov.interview.manager.api

import com.petrukhnov.interview.inventory.model.EquipmentPoolStatus
import java.util.UUID

data class EquipmentPoolManagementResponse(
    val id: UUID,
    val name: String,
    val description: String?,
    val status: EquipmentPoolStatus,
)
