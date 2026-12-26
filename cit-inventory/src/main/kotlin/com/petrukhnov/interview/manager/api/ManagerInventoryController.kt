package com.petrukhnov.interview.manager.api

import com.petrukhnov.interview.manager.service.ManagerInventoryService
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/manager")
class ManagerInventoryController(private val managerInventoryService: ManagerInventoryService) {
    @PostMapping("/pools")
    @ResponseStatus(HttpStatus.CREATED)
    fun createPool(@RequestBody request: CreateEquipmentPoolRequest): EquipmentPoolManagementResponse =
        managerInventoryService.createPool(request)

    @DeleteMapping("/pools/{poolId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun offboardPool(@PathVariable("poolId") poolId: UUID) = managerInventoryService.offboardPool(poolId)

    @PostMapping("/pools/{poolId}/instances")
    @ResponseStatus(HttpStatus.CREATED)
    fun createInstance(
        @PathVariable("poolId") poolId: UUID,
        @RequestBody request: CreateEquipmentInstanceRequest,
    ): EquipmentInstanceResponse = managerInventoryService.createInstance(poolId, request)

    @DeleteMapping("/instances/{instanceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun offboardInstance(@PathVariable("instanceId") instanceId: UUID) =
        managerInventoryService.offboardInstance(instanceId)

    @PostMapping("/instances/{instanceId}/maintenance")
    @ResponseStatus(HttpStatus.CREATED)
    fun createMaintenanceWindow(
        @PathVariable("instanceId") instanceId: UUID,
        @RequestBody request: CreateMaintenanceWindowRequest,
    ): MaintenanceWindowResponse = managerInventoryService.createMaintenanceWindow(instanceId, request)
}
