package com.petrukhnov.interview.notification

import java.time.Instant
import java.util.UUID

data class NotificationResponse(
    val id: UUID,
    val reservationId: UUID,
    val title: String,
    val message: String,
    val createdAt: Instant,
)
