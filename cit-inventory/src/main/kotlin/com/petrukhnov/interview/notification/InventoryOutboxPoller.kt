package com.petrukhnov.interview.notification

import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(name = ["inventory.outbox.enabled"], havingValue = "true", matchIfMissing = true)
class InventoryOutboxPoller(
    private val impactOutboxProcessor: ImpactOutboxProcessor,
    private val notificationDeliveryProcessor: NotificationDeliveryProcessor,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(fixedDelayString = "\${inventory.outbox.impact-poll-interval-ms:300000}")
    fun processImpactEvents() = runProcessor("impact", impactOutboxProcessor::processNext)

    @Scheduled(fixedDelayString = "\${inventory.outbox.poll-interval-ms:1000}")
    fun deliverNotifications() = runProcessor("notification delivery", notificationDeliveryProcessor::processNext)

    private fun runProcessor(workType: String, processor: () -> Boolean) {
        runCatching(processor).onFailure { logger.warn("Failed to process $workType outbox work", it) }
    }
}
