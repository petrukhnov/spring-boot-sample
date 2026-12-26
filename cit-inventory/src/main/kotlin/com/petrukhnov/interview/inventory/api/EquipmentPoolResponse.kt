package com.petrukhnov.interview.inventory.api

import java.util.UUID

data class EquipmentPoolResponse(
    val id: UUID,
    val name: String,
    val description: String?,
    val activeInventoryCount: Long,
)
