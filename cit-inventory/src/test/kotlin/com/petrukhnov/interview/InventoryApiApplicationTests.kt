package com.petrukhnov.interview

import com.petrukhnov.interview.inventory.model.EquipmentPool
import com.petrukhnov.interview.inventory.repository.EquipmentPoolRepository
import com.petrukhnov.interview.reservation.model.Reservation
import com.petrukhnov.interview.reservation.repository.ReservationRepository
import com.petrukhnov.interview.notification.ImpactChangeType
import com.petrukhnov.interview.notification.ImpactOutboxEvent
import com.petrukhnov.interview.notification.ImpactOutboxEventRepository
import com.petrukhnov.interview.notification.LocalNotification
import com.petrukhnov.interview.notification.LocalNotificationRepository
import com.petrukhnov.interview.notification.NotificationDeliveryOutbox
import com.petrukhnov.interview.notification.NotificationDeliveryOutboxRepository
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:inventory;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.rabbitmq.dynamic=false",
    ],
)
class InventoryApiApplicationTests {

    @Autowired
    private lateinit var equipmentPoolRepository: EquipmentPoolRepository

    @Autowired
    private lateinit var reservationRepository: ReservationRepository

    @Autowired
    private lateinit var impactOutboxEventRepository: ImpactOutboxEventRepository

    @Autowired
    private lateinit var localNotificationRepository: LocalNotificationRepository

    @Autowired
    private lateinit var notificationDeliveryOutboxRepository: NotificationDeliveryOutboxRepository

    @Test
    fun migrationCreatesInventoryAndNotificationPersistence() {
        val pool = equipmentPoolRepository.saveAndFlush(EquipmentPool().apply { name = "Test pool" })
        val reservation = reservationRepository.saveAndFlush(
            Reservation().apply {
                ownerId = UUID.randomUUID()
                this.pool = pool
                startsAt = Instant.parse("2026-01-01T10:00:00Z")
                endsAt = Instant.parse("2026-01-01T11:00:00Z")
            },
        )
        val impactEvent = impactOutboxEventRepository.saveAndFlush(
            ImpactOutboxEvent().apply {
                poolId = pool.id
                resourceId = pool.id
                changeType = ImpactChangeType.POOL_OFFBOARDED
            },
        )
        val notification = localNotificationRepository.saveAndFlush(
            LocalNotification().apply {
                ownerId = reservation.ownerId
                sourceEventId = impactEvent.id
                reservationId = reservation.id
                title = "Reservation at risk"
                message = "Inventory availability changed."
            },
        )
        val delivery = notificationDeliveryOutboxRepository.saveAndFlush(
            NotificationDeliveryOutbox().apply { notificationId = notification.id },
        )

        assertNotNull(equipmentPoolRepository.findById(pool.id).orElse(null))
        assertNotNull(reservationRepository.findById(reservation.id).orElse(null))
        assertEquals(impactEvent.id, impactOutboxEventRepository.findById(impactEvent.id).orElseThrow().id)
        assertEquals(notification.ownerId, localNotificationRepository.findById(notification.id).orElseThrow().ownerId)
        assertEquals(notification.id, notificationDeliveryOutboxRepository.findById(delivery.id).orElseThrow().notificationId)
    }
}
