package com.petrukhnov.interview.notification

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "impact_outbox_event")
open class ImpactOutboxEvent {
    @field:Id
    @field:Column(nullable = false)
    open var id: UUID = UUID.randomUUID()

    @field:Column(name = "pool_id", nullable = false)
    open lateinit var poolId: UUID

    @field:Column(name = "resource_id", nullable = false)
    open lateinit var resourceId: UUID

    @field:Enumerated(EnumType.STRING)
    @field:Column(name = "change_type", nullable = false, length = 32)
    open lateinit var changeType: ImpactChangeType

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 32)
    open var status: OutboxStatus = OutboxStatus.PENDING

    @field:Column(name = "created_at", nullable = false)
    open var createdAt: Instant = Instant.now()

    @field:Column(name = "available_at", nullable = false)
    open var availableAt: Instant = Instant.now()

    @field:Column(name = "attempt_count", nullable = false)
    open var attemptCount: Int = 0

    @field:Column(name = "last_error", length = 2000)
    open var lastError: String? = null

    @field:Column(name = "completed_at")
    open var completedAt: Instant? = null
}
