package com.petrukhnov.interview.manager.api

data class CreateEquipmentPoolRequest(
    val name: String,
    val description: String? = null,
)
