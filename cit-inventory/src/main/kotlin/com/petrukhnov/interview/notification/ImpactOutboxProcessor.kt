package com.petrukhnov.interview.notification

import com.petrukhnov.interview.inventory.model.EquipmentPoolStatus
import com.petrukhnov.interview.inventory.model.EquipmentStatus
import com.petrukhnov.interview.inventory.repository.EquipmentInstanceRepository
import com.petrukhnov.interview.inventory.repository.EquipmentPoolRepository
import com.petrukhnov.interview.inventory.repository.MaintenanceWindowRepository
import com.petrukhnov.interview.reservation.model.Reservation
import com.petrukhnov.interview.reservation.model.ReservationStatus
import com.petrukhnov.interview.reservation.repository.ReservationRepository
import java.time.Instant
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ImpactOutboxProcessor(
    private val impactOutboxEventRepository: ImpactOutboxEventRepository,
    private val equipmentPoolRepository: EquipmentPoolRepository,
    private val equipmentInstanceRepository: EquipmentInstanceRepository,
    private val reservationRepository: ReservationRepository,
    private val maintenanceWindowRepository: MaintenanceWindowRepository,
    private val localNotificationRepository: LocalNotificationRepository,
    private val notificationDeliveryOutboxRepository: NotificationDeliveryOutboxRepository,
    @Value("\${inventory.outbox.retry-base-seconds:5}") private val retryBaseSeconds: Long,
) {
    @Transactional
    fun processNext(): Boolean {
        val now = Instant.now()
        val event = impactOutboxEventRepository.findFirstByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            OutboxStatus.PENDING,
            now,
        ) ?: return false
        return processClaimedEvent(event, now)
    }

    @Transactional
    fun processEvent(eventId: UUID): Boolean {
        val now = Instant.now()
        val event = impactOutboxEventRepository.findByIdAndStatusAndAvailableAtLessThanEqual(
            eventId,
            OutboxStatus.PENDING,
            now,
        ) ?: return false
        return processClaimedEvent(event, now)
    }

    private fun processClaimedEvent(event: ImpactOutboxEvent, now: Instant): Boolean {
        event.status = OutboxStatus.PROCESSING

        try {
            val atRiskReservations = assessRisk(event, now)
            atRiskReservations.groupBy { it.ownerId }.forEach { (ownerId, reservations) ->
                val notification = localNotificationRepository.findBySourceEventIdAndOwnerId(event.id, ownerId)
                    ?: localNotificationRepository.save(
                        LocalNotification().apply {
                            this.ownerId = ownerId
                            sourceEventId = event.id
                            reservationId = reservations.first().id
                            title = "Reservation at risk"
                            message = notificationMessage(event, reservations)
                        },
                    )
                if (!notificationDeliveryOutboxRepository.existsByNotificationId(notification.id)) {
                    notificationDeliveryOutboxRepository.save(
                        NotificationDeliveryOutbox().apply { notificationId = notification.id },
                    )
                }
            }
            event.status = OutboxStatus.COMPLETED
            event.completedAt = Instant.now()
            event.lastError = null
        } catch (exception: Exception) {
            event.attemptCount += 1
            event.status = OutboxStatus.PENDING
            event.availableAt = Instant.now().plusSeconds(retryDelay(event.attemptCount))
            event.lastError = (exception.message ?: exception::class.simpleName ?: "processing failed").take(2000)
        }
        return true
    }

    private fun assessRisk(event: ImpactOutboxEvent, now: Instant): List<Reservation> {
        val pool = equipmentPoolRepository.findByIdForUpdate(event.poolId) ?: return emptyList()
        val reservations = reservationRepository.findAllByPool_IdAndStatusAndEndsAtAfter(
            event.poolId,
            ReservationStatus.CONFIRMED,
            now,
        )
        if (reservations.isEmpty()) return emptyList()
        if (pool.status == EquipmentPoolStatus.OFFBOARDED) return reservations

        val activeInstances = equipmentInstanceRepository.findAllByPool_IdAndStatus(event.poolId, EquipmentStatus.ACTIVE)
        val activeInstanceIds = activeInstances.map { it.id }.toSet()
        val firstStart = reservations.minOf { it.startsAt }
        val lastEnd = reservations.maxOf { it.endsAt }
        val maintenanceWindows = if (activeInstanceIds.isEmpty()) {
            emptyList()
        } else {
            maintenanceWindowRepository.findAllByEquipment_IdInAndStartsAtLessThanAndEndsAtGreaterThan(
                activeInstanceIds,
                lastEnd,
                firstStart,
            )
        }

        val boundaries = sortedSetOf<Instant>()
        reservations.forEach {
            boundaries.add(it.startsAt)
            boundaries.add(it.endsAt)
        }
        maintenanceWindows.forEach {
            boundaries.add(it.startsAt)
            boundaries.add(it.endsAt)
        }

        val windowsByInstance = maintenanceWindows.groupBy { it.equipment.id }
        val atRiskIds = mutableSetOf<UUID>()
        val points = boundaries.toList()
        for (index in 0 until points.lastIndex) {
            val point = points[index]
            val overlapping = reservations.filter { it.startsAt <= point && it.endsAt > point }
            if (overlapping.isEmpty()) continue
            val reserved = overlapping.sumOf { it.quantity }
            val unavailableInstances = activeInstanceIds.count { instanceId ->
                windowsByInstance[instanceId].orEmpty().any { it.startsAt <= point && it.endsAt > point }
            }
            val available = activeInstanceIds.size - unavailableInstances
            if (reserved > available) atRiskIds.addAll(overlapping.map { it.id })
        }
        return reservations.filter { it.id in atRiskIds }
    }

    private fun notificationMessage(event: ImpactOutboxEvent, reservations: List<Reservation>): String {
        val reservationIds = reservations.joinToString(", ") { it.id.toString() }
        return "Reservation(s) $reservationIds may be affected by ${event.changeType.name.lowercase().replace('_', ' ')}."
            .take(2000)
    }

    private fun retryDelay(attemptCount: Int): Long =
        (retryBaseSeconds * (1L shl (attemptCount - 1).coerceIn(0, 10))).coerceAtMost(3600)
}
