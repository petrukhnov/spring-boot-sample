package com.petrukhnov.interview.manager.api

import java.time.Instant

data class CreateMaintenanceWindowRequest(
    val startsAt: Instant,
    val endsAt: Instant,
    val reason: String? = null,
)
