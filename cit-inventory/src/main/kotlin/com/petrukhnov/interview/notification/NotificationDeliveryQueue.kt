package com.petrukhnov.interview.notification

import java.time.Instant
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class NotificationDeliveryQueue(
    private val deliveryOutboxRepository: NotificationDeliveryOutboxRepository,
    private val localNotificationRepository: LocalNotificationRepository,
    @Value("\${notification.delivery.retry-base-seconds:5}") private val retryBaseSeconds: Long,
    @Value("\${notification.delivery.lease-seconds:60}") private val leaseSeconds: Long,
) {
    @Transactional
    fun claimNext(): NotificationDeliveryClaim? {
        val now = Instant.now()
        val delivery = deliveryOutboxRepository.findFirstByStatusInAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
            listOf(OutboxStatus.PENDING, OutboxStatus.PROCESSING),
            now,
        ) ?: return null
        delivery.status = OutboxStatus.PROCESSING
        delivery.attemptCount += 1
        delivery.availableAt = now.plusSeconds(leaseSeconds)
        val notification = localNotificationRepository.findById(delivery.notificationId).orElseThrow()
        return NotificationDeliveryClaim(
            outboxId = delivery.id,
            request = NotificationDeliveryRequest(
                notificationId = notification.id,
                userId = notification.ownerId,
                title = notification.title,
                message = notification.message,
            ),
        )
    }

    @Transactional
    fun complete(outboxId: java.util.UUID) {
        val delivery = deliveryOutboxRepository.findById(outboxId).orElseThrow()
        delivery.status = OutboxStatus.COMPLETED
        delivery.completedAt = Instant.now()
        delivery.lastError = null
    }

    @Transactional
    fun retry(outboxId: java.util.UUID, error: String?) {
        val delivery = deliveryOutboxRepository.findById(outboxId).orElseThrow()
        delivery.status = OutboxStatus.PENDING
        delivery.lastError = (error ?: "delivery failed").take(2000)
        delivery.availableAt = Instant.now().plusSeconds(retryDelay(delivery.attemptCount))
    }

    private fun retryDelay(attemptCount: Int): Long =
        (retryBaseSeconds * (1L shl (attemptCount - 1).coerceIn(0, 10))).coerceAtMost(3600)
}
