package com.petrukhnov.interview.notification

import java.util.UUID
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

data class ImpactOutboxWakeUpEvent(val eventId: UUID)

@Component
@ConditionalOnProperty(name = ["inventory.outbox.enabled"], havingValue = "true", matchIfMissing = true)
class ImpactOutboxWakeUpListener(
    private val impactOutboxProcessor: ImpactOutboxProcessor,
) {
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun process(event: ImpactOutboxWakeUpEvent) {
        impactOutboxProcessor.processEvent(event.eventId)
    }
}