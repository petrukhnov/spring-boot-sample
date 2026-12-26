package com.petrukhnov.interview.notification

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import jakarta.persistence.LockModeType
import java.time.Instant
import java.util.UUID

interface ImpactOutboxEventRepository : JpaRepository<ImpactOutboxEvent, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findFirstByStatusAndAvailableAtLessThanEqualOrderByCreatedAtAsc(
        status: OutboxStatus,
        availableAt: Instant,
    ): ImpactOutboxEvent?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByIdAndStatusAndAvailableAtLessThanEqual(
        id: UUID,
        status: OutboxStatus,
        availableAt: Instant,
    ): ImpactOutboxEvent?
}
