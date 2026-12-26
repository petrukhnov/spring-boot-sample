package com.petrukhnov.interview.notification

import java.util.UUID

data class NotificationDeliveryRequest(
    val notificationId: UUID,
    val userId: UUID,
    val title: String,
    val message: String,
)
