package com.petrukhnov.interview.inventory.api

import com.petrukhnov.interview.inventory.service.InventoryService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/inventory/pools")
class InventoryController(private val inventoryService: InventoryService) {
    @GetMapping
    fun pools(): List<EquipmentPoolResponse> = inventoryService.activePools()
}
