package com.petrukhnov.interview.reservation.api

import java.time.Instant
import java.util.UUID

data class CreateReservationRequest(
    val poolId: UUID,
    val quantity: Int,
    val startsAt: Instant,
    val endsAt: Instant,
)
