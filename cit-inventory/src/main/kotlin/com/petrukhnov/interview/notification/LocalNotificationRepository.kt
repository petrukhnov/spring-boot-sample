package com.petrukhnov.interview.notification

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface LocalNotificationRepository : JpaRepository<LocalNotification, UUID> {
    fun findAllByOwnerIdOrderByCreatedAtDesc(ownerId: UUID): List<LocalNotification>

    fun findBySourceEventIdAndOwnerId(sourceEventId: UUID, ownerId: UUID): LocalNotification?
}
