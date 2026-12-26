package com.petrukhnov.interview.notification

import java.util.UUID

data class NotificationMessage(
    val notificationId: UUID,
    val userId: UUID,
    val title: String,
    val message: String,
)