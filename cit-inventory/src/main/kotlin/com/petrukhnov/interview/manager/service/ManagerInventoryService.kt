package com.petrukhnov.interview.manager.service

import com.petrukhnov.interview.inventory.model.EquipmentInstance
import com.petrukhnov.interview.inventory.model.EquipmentPool
import com.petrukhnov.interview.inventory.model.EquipmentPoolStatus
import com.petrukhnov.interview.inventory.model.EquipmentStatus
import com.petrukhnov.interview.inventory.model.MaintenanceWindow
import com.petrukhnov.interview.inventory.repository.EquipmentInstanceRepository
import com.petrukhnov.interview.inventory.repository.EquipmentPoolRepository
import com.petrukhnov.interview.inventory.repository.MaintenanceWindowRepository
import com.petrukhnov.interview.manager.api.CreateEquipmentInstanceRequest
import com.petrukhnov.interview.manager.api.CreateEquipmentPoolRequest
import com.petrukhnov.interview.manager.api.CreateMaintenanceWindowRequest
import com.petrukhnov.interview.manager.api.EquipmentInstanceResponse
import com.petrukhnov.interview.manager.api.EquipmentPoolManagementResponse
import com.petrukhnov.interview.manager.api.MaintenanceWindowResponse
import com.petrukhnov.interview.notification.ImpactChangeType
import com.petrukhnov.interview.notification.ImpactOutboxEvent
import com.petrukhnov.interview.notification.ImpactOutboxEventRepository
import com.petrukhnov.interview.notification.ImpactOutboxWakeUpEvent
import java.util.UUID
import org.springframework.context.ApplicationEventPublisher
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class ManagerInventoryService(
    private val equipmentPoolRepository: EquipmentPoolRepository,
    private val equipmentInstanceRepository: EquipmentInstanceRepository,
    private val maintenanceWindowRepository: MaintenanceWindowRepository,
    private val impactOutboxEventRepository: ImpactOutboxEventRepository,
    private val applicationEventPublisher: ApplicationEventPublisher,
) {
    @Transactional
    fun createPool(request: CreateEquipmentPoolRequest): EquipmentPoolManagementResponse {
        validateText(request.name, "name", 150)
        if (request.description != null && request.description.length > 500) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "description must be at most 500 characters")
        }
        if (equipmentPoolRepository.existsByName(request.name)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "equipment pool name already exists")
        }
        val pool = equipmentPoolRepository.save(
            EquipmentPool().apply {
                name = request.name
                description = request.description
            },
        )
        return pool.toManagementResponse()
    }

    @Transactional
    fun offboardPool(poolId: UUID) {
        val pool = findPoolForUpdate(poolId)
        if (pool.status == EquipmentPoolStatus.OFFBOARDED) return

        pool.status = EquipmentPoolStatus.OFFBOARDED
        enqueueImpact(pool.id, pool.id, ImpactChangeType.POOL_OFFBOARDED)
    }

    @Transactional
    fun createInstance(poolId: UUID, request: CreateEquipmentInstanceRequest): EquipmentInstanceResponse {
        validateText(request.name, "name", 150)
        val pool = findPoolForUpdate(poolId)
        if (pool.status != EquipmentPoolStatus.ACTIVE) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "equipment pool is not active")
        }
        if (equipmentInstanceRepository.existsByPool_IdAndName(pool.id, request.name)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "equipment instance name already exists in pool")
        }
        val instance = equipmentInstanceRepository.save(
            EquipmentInstance().apply {
                this.pool = pool
                name = request.name
            },
        )
        return instance.toResponse()
    }

    @Transactional
    fun offboardInstance(instanceId: UUID) {
        val instance = findInstance(instanceId)
        val pool = findPoolForUpdate(instance.pool.id)
        if (instance.status == EquipmentStatus.OFFBOARDED) return

        instance.status = EquipmentStatus.OFFBOARDED
        enqueueImpact(pool.id, instance.id, ImpactChangeType.INSTANCE_OFFBOARDED)
    }

    @Transactional
    fun createMaintenanceWindow(
        instanceId: UUID,
        request: CreateMaintenanceWindowRequest,
    ): MaintenanceWindowResponse {
        validateInterval(request.startsAt, request.endsAt)
        if (request.reason != null && request.reason.length > 500) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "reason must be at most 500 characters")
        }

        val instance = findInstance(instanceId)
        val pool = findPoolForUpdate(instance.pool.id)
        if (pool.status != EquipmentPoolStatus.ACTIVE || instance.status != EquipmentStatus.ACTIVE) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "maintenance requires active inventory")
        }

        val window = maintenanceWindowRepository.save(
            MaintenanceWindow().apply {
                equipment = instance
                startsAt = request.startsAt
                endsAt = request.endsAt
                reason = request.reason
            },
        )
        enqueueImpact(pool.id, instance.id, ImpactChangeType.MAINTENANCE_CREATED)
        return window.toResponse()
    }

    private fun findPoolForUpdate(poolId: UUID): EquipmentPool =
        equipmentPoolRepository.findByIdForUpdate(poolId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "equipment pool not found")

    private fun findInstance(instanceId: UUID): EquipmentInstance =
        equipmentInstanceRepository.findById(instanceId).orElse(null)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "equipment instance not found")

    private fun validateText(value: String, field: String, maxLength: Int) {
        if (value.isBlank() || value.length > maxLength) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "$field must contain 1 to $maxLength characters")
        }
    }

    private fun validateInterval(startsAt: java.time.Instant, endsAt: java.time.Instant) {
        if (!startsAt.isBefore(endsAt)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "startsAt must be before endsAt")
        }
    }

    private fun enqueueImpact(poolId: UUID, resourceId: UUID, changeType: ImpactChangeType) {
        val event = impactOutboxEventRepository.save(
            ImpactOutboxEvent().apply {
                this.poolId = poolId
                this.resourceId = resourceId
                this.changeType = changeType
            },
        )
        applicationEventPublisher.publishEvent(ImpactOutboxWakeUpEvent(event.id))
    }

    private fun EquipmentPool.toManagementResponse() = EquipmentPoolManagementResponse(
        id = id,
        name = name,
        description = description,
        status = status,
    )

    private fun EquipmentInstance.toResponse() = EquipmentInstanceResponse(
        id = id,
        poolId = pool.id,
        name = name,
        status = status,
    )

    private fun MaintenanceWindow.toResponse() = MaintenanceWindowResponse(
        id = id,
        equipmentId = equipment.id,
        startsAt = startsAt,
        endsAt = endsAt,
        reason = reason,
    )
}
