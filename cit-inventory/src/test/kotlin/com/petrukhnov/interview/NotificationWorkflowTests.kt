package com.petrukhnov.interview

import com.petrukhnov.interview.inventory.model.EquipmentInstance
import com.petrukhnov.interview.inventory.model.EquipmentPool
import com.petrukhnov.interview.inventory.model.EquipmentStatus
import com.petrukhnov.interview.inventory.repository.EquipmentInstanceRepository
import com.petrukhnov.interview.inventory.repository.EquipmentPoolRepository
import com.petrukhnov.interview.notification.ImpactChangeType
import com.petrukhnov.interview.notification.ImpactOutboxEvent
import com.petrukhnov.interview.notification.ImpactOutboxEventRepository
import com.petrukhnov.interview.notification.ImpactOutboxProcessor
import com.petrukhnov.interview.notification.LocalNotification
import com.petrukhnov.interview.notification.LocalNotificationRepository
import com.petrukhnov.interview.notification.NotificationDeliveryOutboxRepository
import com.petrukhnov.interview.notification.NotificationDeliveryProcessor
import com.petrukhnov.interview.notification.OutboxStatus
import com.petrukhnov.interview.reservation.api.CreateReservationRequest
import com.petrukhnov.interview.reservation.model.Reservation
import com.petrukhnov.interview.reservation.repository.ReservationRepository
import com.petrukhnov.interview.reservation.service.ReservationService
import java.time.Instant
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:notification-workflow;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "auth.oauth.issuer=http://auth.test",
        "auth.oauth.audience=inventory-api",
        "auth.oauth.jwk-set-uri=http://localhost:9999/oauth2/jwks",
        "inventory.outbox.enabled=false",
        "spring.rabbitmq.dynamic=false",
        "notification.delivery.retry-base-seconds=0",
    ],
)
@AutoConfigureMockMvc
@Import(TestJwtConfiguration::class)
class NotificationWorkflowTests @Autowired constructor(
    private val mockMvc: MockMvc,
    private val equipmentPoolRepository: EquipmentPoolRepository,
    private val equipmentInstanceRepository: EquipmentInstanceRepository,
    private val reservationRepository: ReservationRepository,
    private val reservationService: ReservationService,
    private val impactOutboxEventRepository: ImpactOutboxEventRepository,
    private val impactOutboxProcessor: ImpactOutboxProcessor,
    private val localNotificationRepository: LocalNotificationRepository,
    private val notificationDeliveryOutboxRepository: NotificationDeliveryOutboxRepository,
    private val notificationDeliveryProcessor: NotificationDeliveryProcessor,
) {
    @Test
    fun `impact notifications are owner scoped and survive outbound delivery retries`() {
        val firstOwner = UUID.randomUUID()
        val secondOwner = UUID.randomUUID()
        val pool = equipmentPoolRepository.save(EquipmentPool().apply {
            name = "notification-workflow-${UUID.randomUUID()}"
        })
        val instances = (1..2).map { index ->
            equipmentInstanceRepository.save(
                EquipmentInstance().apply {
                    this.pool = pool
                    name = "instance-$index"
                },
            )
        }
        val startsAt = Instant.now().plusSeconds(120)
        val endsAt = startsAt.plusSeconds(3600)
        reservationService.createReservation(firstOwner, CreateReservationRequest(pool.id, 1, startsAt, endsAt))
        reservationService.createReservation(secondOwner, CreateReservationRequest(pool.id, 1, startsAt, endsAt))

        mockMvc.perform(delete("/api/manager/instances/${instances.first().id}").with(managerJwt()))
            .andExpect(status().isNoContent)

        val impactEvent = impactOutboxEventRepository.findAll().single { it.poolId == pool.id }
        assertEquals(OutboxStatus.PENDING, impactEvent.status)
        assertTrue(localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(firstOwner).isEmpty())
        assertTrue(localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(secondOwner).isEmpty())
        assertTrue(impactOutboxProcessor.processNext())
        assertEquals(OutboxStatus.COMPLETED, impactOutboxEventRepository.findById(impactEvent.id).orElseThrow().status)

        val firstOwnerNotifications = localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(firstOwner)
        val secondOwnerNotifications = localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(secondOwner)
        assertEquals(1, firstOwnerNotifications.size)
        assertEquals(1, secondOwnerNotifications.size)
        assertEquals(2, notificationDeliveryOutboxRepository.findAll().size)

        val firstOwnerResponse = mockMvc.perform(get("/api/notifications").with(userJwt(firstOwner)))
            .andReturn().response.contentAsString
        assertTrue(firstOwnerResponse.contains(firstOwnerNotifications.single().id.toString()))
        assertFalse(firstOwnerResponse.contains(secondOwnerNotifications.single().id.toString()))

        assertTrue(notificationDeliveryProcessor.processNext())
        val delivery = notificationDeliveryOutboxRepository
            .findByNotificationId(firstOwnerNotifications.single().id)!!
        assertEquals(OutboxStatus.PENDING, delivery.status)
        assertEquals(1, delivery.attemptCount)
        assertTrue(delivery.lastError != null)
        assertEquals(1, localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(firstOwner).size)

        assertTrue(notificationDeliveryProcessor.processNext())
        assertEquals(
            2,
            notificationDeliveryOutboxRepository.findByNotificationId(firstOwnerNotifications.single().id)!!.attemptCount,
        )
        assertEquals(EquipmentStatus.OFFBOARDED, equipmentInstanceRepository.findById(instances.first().id).orElseThrow().status)
    }

    @Test
    fun `ended reservations are not notified when pool is offboarded`() {
        val ownerId = UUID.randomUUID()
        val pool = equipmentPoolRepository.save(EquipmentPool().apply {
            name = "ended-reservation-${UUID.randomUUID()}"
        })
        val endedAt = Instant.now().minusSeconds(1)
        reservationRepository.save(
            Reservation().apply {
                this.ownerId = ownerId
                this.pool = pool
                quantity = 1
                startsAt = endedAt.minusSeconds(3600)
                endsAt = endedAt
            },
        )

        mockMvc.perform(delete("/api/manager/pools/${pool.id}").with(managerJwt()))
            .andExpect(status().isNoContent)

        val impactEvent = impactOutboxEventRepository.findAll().single { it.poolId == pool.id }
        assertTrue(localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId).isEmpty())
        assertTrue(impactOutboxProcessor.processNext())
        assertEquals(OutboxStatus.COMPLETED, impactOutboxEventRepository.findById(impactEvent.id).orElseThrow().status)
        assertTrue(localNotificationRepository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId).isEmpty())
    }

    @Test
    fun `manager can only read own reservations and notifications`() {
        val managerId = UUID.randomUUID()
        val otherOwnerId = UUID.randomUUID()
        val pool = equipmentPoolRepository.save(EquipmentPool().apply {
            name = "manager-owner-scope-${UUID.randomUUID()}"
        })
        repeat(2) { index ->
            equipmentInstanceRepository.save(
                EquipmentInstance().apply {
                    this.pool = pool
                    name = "manager-owner-instance-$index"
                },
            )
        }
        val startsAt = Instant.now().plusSeconds(120)
        val endsAt = startsAt.plusSeconds(3600)
        val managerReservation = reservationService.createReservation(
            managerId,
            CreateReservationRequest(pool.id, 1, startsAt, endsAt),
        )
        val otherReservation = reservationService.createReservation(
            otherOwnerId,
            CreateReservationRequest(pool.id, 1, startsAt, endsAt),
        )
        val managerEvent = impactOutboxEventRepository.save(
            ImpactOutboxEvent().apply {
                poolId = pool.id
                resourceId = pool.id
                changeType = ImpactChangeType.POOL_OFFBOARDED
            },
        )
        val otherEvent = impactOutboxEventRepository.save(
            ImpactOutboxEvent().apply {
                poolId = pool.id
                resourceId = pool.id
                changeType = ImpactChangeType.POOL_OFFBOARDED
            },
        )
        val managerNotification = localNotificationRepository.save(
            LocalNotification().apply {
                ownerId = managerId
                sourceEventId = managerEvent.id
                reservationId = managerReservation.id
                title = "Manager notification"
                message = "Owned by manager"
            },
        )
        val otherNotification = localNotificationRepository.save(
            LocalNotification().apply {
                ownerId = otherOwnerId
                sourceEventId = otherEvent.id
                reservationId = otherReservation.id
                title = "Other notification"
                message = "Owned by another user"
            },
        )

        val reservations = mockMvc.perform(get("/api/reservations").with(managerJwt(managerId)))
            .andReturn().response.contentAsString
        assertTrue(reservations.contains(managerReservation.id.toString()))
        assertFalse(reservations.contains(otherReservation.id.toString()))

        val notifications = mockMvc.perform(get("/api/notifications").with(managerJwt(managerId)))
            .andReturn().response.contentAsString
        assertTrue(notifications.contains(managerNotification.id.toString()))
        assertFalse(notifications.contains(otherNotification.id.toString()))
    }

    private fun userJwt(userId: UUID) = jwt().jwt(
        Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .subject(userId.toString())
            .build(),
    )

    private fun managerJwt(managerId: UUID = UUID.randomUUID()) = jwt().jwt(
        Jwt.withTokenValue("manager-token")
            .header("alg", "none")
            .subject(managerId.toString())
            .build(),
    ).authorities(SimpleGrantedAuthority("ROLE_inventory_manager"))
}
