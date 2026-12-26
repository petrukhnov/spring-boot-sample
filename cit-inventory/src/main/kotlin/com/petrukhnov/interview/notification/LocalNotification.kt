package com.petrukhnov.interview.notification

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import java.time.Instant
import java.util.UUID

@Entity
@Table(
    name = "user_notification",
    uniqueConstraints = [
        UniqueConstraint(name = "uk_user_notification_event_owner", columnNames = ["source_event_id", "owner_id"]),
    ],
)
open class LocalNotification {
    @field:Id
    @field:Column(nullable = false)
    open var id: UUID = UUID.randomUUID()

    @field:Column(name = "owner_id", nullable = false)
    open lateinit var ownerId: UUID

    @field:Column(name = "source_event_id", nullable = false)
    open lateinit var sourceEventId: UUID

    @field:Column(name = "reservation_id", nullable = false)
    open lateinit var reservationId: UUID

    @field:Column(nullable = false, length = 150)
    open lateinit var title: String

    @field:Column(nullable = false, length = 2000)
    open lateinit var message: String

    @field:Column(name = "created_at", nullable = false)
    open var createdAt: Instant = Instant.now()
}
