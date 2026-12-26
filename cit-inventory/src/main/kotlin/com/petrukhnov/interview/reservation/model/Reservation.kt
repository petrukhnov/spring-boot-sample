package com.petrukhnov.interview.reservation.model

import com.petrukhnov.interview.inventory.model.EquipmentPool

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "reservation")
open class Reservation {
    @field:Id
    @field:Column(nullable = false)
    open var id: UUID = UUID.randomUUID()

    @field:Column(name = "owner_id", nullable = false)
    open lateinit var ownerId: UUID

    @field:ManyToOne(fetch = FetchType.LAZY, optional = false)
    @field:JoinColumn(name = "pool_id", nullable = false)
    open lateinit var pool: EquipmentPool

    @field:Column(nullable = false)
    open var quantity: Int = 1

    @field:Column(name = "starts_at", nullable = false)
    open lateinit var startsAt: Instant

    @field:Column(name = "ends_at", nullable = false)
    open lateinit var endsAt: Instant

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 32)
    open var status: ReservationStatus = ReservationStatus.CONFIRMED
}
