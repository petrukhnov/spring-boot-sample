package com.petrukhnov.interview.reservation.service

import com.petrukhnov.interview.inventory.model.EquipmentPoolStatus
import com.petrukhnov.interview.inventory.model.EquipmentStatus
import com.petrukhnov.interview.inventory.repository.EquipmentInstanceRepository
import com.petrukhnov.interview.inventory.repository.EquipmentPoolRepository
import com.petrukhnov.interview.inventory.repository.MaintenanceWindowRepository
import com.petrukhnov.interview.reservation.api.CreateReservationRequest
import com.petrukhnov.interview.reservation.api.ReservationResponse
import com.petrukhnov.interview.reservation.model.Reservation
import com.petrukhnov.interview.reservation.model.ReservationStatus
import com.petrukhnov.interview.reservation.repository.ReservationRepository
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class ReservationService(
    private val equipmentPoolRepository: EquipmentPoolRepository,
    private val equipmentInstanceRepository: EquipmentInstanceRepository,
    private val reservationRepository: ReservationRepository,
    private val maintenanceWindowRepository: MaintenanceWindowRepository,
) {
    @Transactional
    fun createReservation(ownerId: UUID, request: CreateReservationRequest): ReservationResponse {
        if (request.quantity <= 0) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity must be positive")
        }
        if (!request.startsAt.isBefore(request.endsAt)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "startsAt must be before endsAt")
        }

        val pool = equipmentPoolRepository.findByIdForUpdate(request.poolId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "equipment pool not found")
        if (pool.status != EquipmentPoolStatus.ACTIVE) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "equipment pool is not active")
        }

        ensureCapacity(pool.id, request)
        val reservation = reservationRepository.save(
            Reservation().apply {
                this.ownerId = ownerId
                this.pool = pool
                quantity = request.quantity
                startsAt = request.startsAt
                endsAt = request.endsAt
            },
        )
        return reservation.toResponse()
    }

    @Transactional(readOnly = true)
    fun reservations(ownerId: UUID): List<ReservationResponse> =
        reservationRepository.findAllByOwnerIdOrderByStartsAtDesc(ownerId).map { it.toResponse() }

    @Transactional
    fun cancelReservation(reservationId: UUID, ownerId: UUID) {
        val reservation = reservationRepository.findByIdAndOwnerId(reservationId, ownerId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "reservation not found")
        reservation.status = ReservationStatus.CANCELLED
    }

    private fun ensureCapacity(poolId: UUID, request: CreateReservationRequest) {
        val activeInstances = equipmentInstanceRepository.findAllByPool_IdAndStatus(poolId, EquipmentStatus.ACTIVE)
        val activeInstanceIds = activeInstances.map { it.id }.toSet()
        val reservations = reservationRepository.findAllByPool_IdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
            poolId,
            ReservationStatus.CONFIRMED,
            request.endsAt,
            request.startsAt,
        )
        val maintenanceWindows = if (activeInstanceIds.isEmpty()) {
            emptyList()
        } else {
            maintenanceWindowRepository.findAllByEquipment_IdInAndStartsAtLessThanAndEndsAtGreaterThan(
                activeInstanceIds,
                request.endsAt,
                request.startsAt,
            )
        }

        val boundaries = sortedSetOf(request.startsAt, request.endsAt)
        reservations.forEach { reservation ->
            reservation.startsAt.takeIf { it > request.startsAt && it < request.endsAt }?.let(boundaries::add)
            reservation.endsAt.takeIf { it > request.startsAt && it < request.endsAt }?.let(boundaries::add)
        }
        maintenanceWindows.forEach { window ->
            window.startsAt.takeIf { it > request.startsAt && it < request.endsAt }?.let(boundaries::add)
            window.endsAt.takeIf { it > request.startsAt && it < request.endsAt }?.let(boundaries::add)
        }

        val points = boundaries.toList()
        val windowsByInstance = maintenanceWindows.groupBy { it.equipment.id }
        for (index in 0 until points.lastIndex) {
            val point = points[index]
            val reserved = reservations.asSequence()
                .filter { it.startsAt <= point && it.endsAt > point }
                .sumOf { it.quantity }
            val underMaintenance = activeInstanceIds.count { instanceId ->
                windowsByInstance[instanceId].orEmpty().any { it.startsAt <= point && it.endsAt > point }
            }
            val available = activeInstanceIds.size - underMaintenance
            if (reserved + request.quantity > available) {
                throw ResponseStatusException(HttpStatus.CONFLICT, "insufficient inventory for requested interval")
            }
        }
    }

    private fun Reservation.toResponse() = ReservationResponse(
        id = id,
        ownerId = ownerId,
        poolId = pool.id,
        quantity = quantity,
        startsAt = startsAt,
        endsAt = endsAt,
        status = status,
    )
}
