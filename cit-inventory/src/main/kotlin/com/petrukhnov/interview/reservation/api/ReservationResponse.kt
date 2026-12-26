package com.petrukhnov.interview.reservation.api

import com.petrukhnov.interview.reservation.model.ReservationStatus
import java.time.Instant
import java.util.UUID

data class ReservationResponse(
    val id: UUID,
    val ownerId: UUID,
    val poolId: UUID,
    val quantity: Int,
    val startsAt: Instant,
    val endsAt: Instant,
    val status: ReservationStatus,
)
