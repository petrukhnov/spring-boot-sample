package com.petrukhnov.interview.notification

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class UserNotificationService(private val localNotificationRepository: LocalNotificationRepository) {
    @Transactional(readOnly = true)
    fun notifications(ownerId: UUID): List<NotificationResponse> =
        localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId).map { notification ->
            NotificationResponse(
                id = notification.id,
                reservationId = notification.reservationId,
                title = notification.title,
                message = notification.message,
                createdAt = notification.createdAt,
            )
        }
}
