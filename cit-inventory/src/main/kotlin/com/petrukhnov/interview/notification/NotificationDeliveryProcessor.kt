package com.petrukhnov.interview.notification

import org.springframework.stereotype.Service

@Service
class NotificationDeliveryProcessor(
    private val notificationDeliveryQueue: NotificationDeliveryQueue,
    private val notificationDeliveryClient: NotificationDeliveryClient,
) {
    fun processNext(): Boolean {
        val claim = notificationDeliveryQueue.claimNext() ?: return false
        try {
            notificationDeliveryClient.deliver(claim.request)
            notificationDeliveryQueue.complete(claim.outboxId)
        } catch (exception: Exception) {
            notificationDeliveryQueue.retry(claim.outboxId, exception.message)
        }
        return true
    }
}
