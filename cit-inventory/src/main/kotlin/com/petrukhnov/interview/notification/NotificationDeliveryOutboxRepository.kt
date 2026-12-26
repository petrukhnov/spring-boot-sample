package com.petrukhnov.interview.notification

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import jakarta.persistence.LockModeType
import java.time.Instant
import java.util.UUID

interface NotificationDeliveryOutboxRepository : JpaRepository<NotificationDeliveryOutbox, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findFirstByStatusInAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
        statuses: Collection<OutboxStatus>,
        availableAt: Instant,
    ): NotificationDeliveryOutbox?

    fun existsByNotificationId(notificationId: UUID): Boolean

    fun findByNotificationId(notificationId: UUID): NotificationDeliveryOutbox?
}
