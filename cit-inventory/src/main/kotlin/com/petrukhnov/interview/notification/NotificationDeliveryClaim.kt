package com.petrukhnov.interview.notification

import java.util.UUID

data class NotificationDeliveryClaim(
    val outboxId: UUID,
    val request: NotificationDeliveryRequest,
)
