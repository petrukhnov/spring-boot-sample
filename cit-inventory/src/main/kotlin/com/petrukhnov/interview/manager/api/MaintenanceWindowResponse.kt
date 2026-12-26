package com.petrukhnov.interview.manager.api

import java.time.Instant
import java.util.UUID

data class MaintenanceWindowResponse(
    val id: UUID,
    val equipmentId: UUID,
    val startsAt: Instant,
    val endsAt: Instant,
    val reason: String?,
)
