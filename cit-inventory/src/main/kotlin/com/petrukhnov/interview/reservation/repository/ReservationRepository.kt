package com.petrukhnov.interview.reservation.repository

import com.petrukhnov.interview.reservation.model.Reservation
import com.petrukhnov.interview.reservation.model.ReservationStatus

import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import java.util.UUID

interface ReservationRepository : JpaRepository<Reservation, UUID> {
    fun findAllByOwnerIdOrderByStartsAtDesc(ownerId: UUID): List<Reservation>

    fun findAllByPool_IdAndStatusAndEndsAtAfter(
        poolId: UUID,
        status: ReservationStatus,
        endsAt: Instant,
    ): List<Reservation>

    fun findByIdAndOwnerId(id: UUID, ownerId: UUID): Reservation?

    fun findAllByPool_IdAndStatusAndStartsAtLessThanAndEndsAtGreaterThan(
        poolId: UUID,
        status: ReservationStatus,
        endsAt: Instant,
        startsAt: Instant,
    ): List<Reservation>
}
