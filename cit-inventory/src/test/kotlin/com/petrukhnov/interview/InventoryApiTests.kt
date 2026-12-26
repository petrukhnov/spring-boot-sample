package com.petrukhnov.interview

import com.petrukhnov.interview.inventory.model.EquipmentInstance
import com.petrukhnov.interview.inventory.model.EquipmentPool
import com.petrukhnov.interview.inventory.model.EquipmentPoolStatus
import com.petrukhnov.interview.inventory.model.EquipmentStatus
import com.petrukhnov.interview.inventory.model.MaintenanceWindow
import com.petrukhnov.interview.inventory.repository.EquipmentInstanceRepository
import com.petrukhnov.interview.inventory.repository.EquipmentPoolRepository
import com.petrukhnov.interview.inventory.repository.MaintenanceWindowRepository
import com.petrukhnov.interview.reservation.api.CreateReservationRequest
import com.petrukhnov.interview.reservation.model.Reservation
import com.petrukhnov.interview.reservation.model.ReservationStatus
import com.petrukhnov.interview.reservation.repository.ReservationRepository
import com.petrukhnov.interview.notification.ImpactChangeType
import com.petrukhnov.interview.notification.ImpactOutboxEventRepository
import com.petrukhnov.interview.reservation.service.ReservationService
import java.time.Instant
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.server.ResponseStatusException

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:inventory;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "auth.oauth.issuer=http://auth.test",
        "auth.oauth.audience=inventory-api",
        "auth.oauth.jwk-set-uri=http://localhost:9999/oauth2/jwks",
        "spring.rabbitmq.dynamic=false",
    ],
)
@AutoConfigureMockMvc
@Import(TestJwtConfiguration::class)
class InventoryApiTests @Autowired constructor(
    private val mockMvc: MockMvc,
    private val reservationService: ReservationService,
    private val equipmentPoolRepository: EquipmentPoolRepository,
    private val equipmentInstanceRepository: EquipmentInstanceRepository,
    private val reservationRepository: ReservationRepository,
    private val maintenanceWindowRepository: MaintenanceWindowRepository,
    private val impactOutboxEventRepository: ImpactOutboxEventRepository,
) {
    @Test
    fun `catalog returns active pools and current active inventory counts`() {
        val pool = createPool(activeInstances = 2)
        val offboardedPool = createPool(status = EquipmentPoolStatus.OFFBOARDED, activeInstances = 4)

        val catalog = mockMvc.perform(get("/api/inventory/pools").with(userJwt(USER_ID)))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        assertTrue(catalog.contains("\"id\":\"${pool.id}\""))
        val poolRecord = catalog.substringAfter("\"id\":\"${pool.id}\"").substringBefore("}")
        assertTrue(poolRecord.contains("\"activeInventoryCount\":2"))
        assertFalse(catalog.contains("\"id\":\"${offboardedPool.id}\""))
    }

    @Test
    fun `reservation creation listing and cancellation are owner scoped`() {
        val pool = createPool()
        val owned = createReservation(pool, USER_ID, START, END)
        val other = createReservation(pool, OTHER_USER_ID, END, END.plusSeconds(3600))

        val reservations = mockMvc.perform(get("/api/reservations").with(userJwt(USER_ID)))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString
        assertTrue(reservations.contains(owned.id.toString()))
        assertFalse(reservations.contains(other.id.toString()))

        mockMvc.perform(delete("/api/reservations/${other.id}").with(userJwt(USER_ID)))
            .andExpect(status().isNotFound)
        assertEquals(ReservationStatus.CONFIRMED, reservationRepository.findById(other.id).orElseThrow().status)

        mockMvc.perform(delete("/api/reservations/${owned.id}").with(userJwt(USER_ID)))
            .andExpect(status().isNoContent)
        assertEquals(ReservationStatus.CANCELLED, reservationRepository.findById(owned.id).orElseThrow().status)
    }

    @Test
    fun `reservation rejects nonpositive quantities and overlapping demand`() {
        val pool = createPool()
        val request = request(pool.id, quantity = 1, startsAt = START, endsAt = END)

        mockMvc.perform(
            post("/api/reservations")
                .with(userJwt(USER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson(request.copy(quantity = 0))),
        ).andExpect(status().isBadRequest)

        createReservation(pool, OTHER_USER_ID, START, END)
        mockMvc.perform(
            post("/api/reservations")
                .with(userJwt(USER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson(request)),
        ).andExpect(status().isConflict)
    }

    @Test
    fun `reservation allows adjacent intervals and rejects maintenance overlap`() {
        val adjacentPool = createPool()
        createReservation(adjacentPool, OTHER_USER_ID, START, END)
        mockMvc.perform(
            post("/api/reservations")
                .with(userJwt(USER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson(request(adjacentPool.id, 1, END, END.plusSeconds(3600)))),
        ).andExpect(status().isCreated)

        val maintenancePool = createPool()
        val instance = equipmentInstanceRepository.findAllByPool_IdAndStatus(
            maintenancePool.id,
            EquipmentStatus.ACTIVE,
        ).single()
        maintenanceWindowRepository.save(
            MaintenanceWindow().apply {
                equipment = instance
                startsAt = START.plusSeconds(1800)
                endsAt = END
            },
        )
        mockMvc.perform(
            post("/api/reservations")
                .with(userJwt(USER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson(request(maintenancePool.id, 1, START, END))),
        ).andExpect(status().isConflict)
    }

    @Test
    fun `concurrent reservation attempts serialize on the pool row`() {
        val pool = createPool()
        val request = request(pool.id, 1, START, END)
        val ready = CountDownLatch(2)
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        val successes = AtomicInteger()
        val conflicts = AtomicInteger()

        try {
            val attempts = (1..2).map { index ->
                executor.submit {
                    ready.countDown()
                    assertTrue(start.await(5, TimeUnit.SECONDS))
                    try {
                        reservationService.createReservation(UUID.nameUUIDFromBytes("owner-$index".toByteArray()), request)
                        successes.incrementAndGet()
                    } catch (exception: ResponseStatusException) {
                        if (exception.statusCode == HttpStatus.CONFLICT) {
                            conflicts.incrementAndGet()
                        } else {
                            throw exception
                        }
                    }
                }
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS))
            start.countDown()
            attempts.forEach { it.get(10, TimeUnit.SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertEquals(1, successes.get())
        assertEquals(1, conflicts.get())
    }

    @Test
    fun `reservation routes require authentication`() {
        mockMvc.perform(get("/api/reservations"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `manager lifecycle changes are role restricted and preserve reservations`() {
        mockMvc.perform(
            post("/api/manager/pools")
                .with(userJwt(USER_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"pool-user-forbidden"}"""),
        ).andExpect(status().isForbidden)

        val poolResponse = mockMvc.perform(
            post("/api/manager/pools")
                .with(managerJwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"manager-pool-${UUID.randomUUID()}"}"""),
        ).andExpect(status().isCreated).andReturn().response.contentAsString
        val poolId = responseId(poolResponse)
        val pool = equipmentPoolRepository.findById(poolId).orElseThrow()

        val instanceResponse = mockMvc.perform(
            post("/api/manager/pools/$poolId/instances")
                .with(managerJwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"instance-${UUID.randomUUID()}"}"""),
        ).andExpect(status().isCreated).andReturn().response.contentAsString
        val instanceId = responseId(instanceResponse)
        val reservation = createReservation(pool, USER_ID, START, END)

        mockMvc.perform(
            post("/api/manager/instances/$instanceId/maintenance")
                .with(managerJwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(maintenanceJson(START, END)),
        ).andExpect(status().isCreated)
        assertEquals(ReservationStatus.CONFIRMED, reservationRepository.findById(reservation.id).orElseThrow().status)
        assertTrue(
            impactOutboxEventRepository.findAll().any {
                it.resourceId == instanceId && it.changeType == ImpactChangeType.MAINTENANCE_CREATED
            },
        )

        mockMvc.perform(delete("/api/manager/instances/$instanceId").with(managerJwt()))
            .andExpect(status().isNoContent)
        assertEquals(EquipmentStatus.OFFBOARDED, equipmentInstanceRepository.findById(instanceId).orElseThrow().status)
        assertEquals(ReservationStatus.CONFIRMED, reservationRepository.findById(reservation.id).orElseThrow().status)

        mockMvc.perform(delete("/api/manager/pools/$poolId").with(managerJwt()))
            .andExpect(status().isNoContent)
        assertEquals(EquipmentPoolStatus.OFFBOARDED, equipmentPoolRepository.findById(poolId).orElseThrow().status)
        assertEquals(ReservationStatus.CONFIRMED, reservationRepository.findById(reservation.id).orElseThrow().status)
        assertTrue(
            impactOutboxEventRepository.findAll().any {
                it.resourceId == poolId && it.changeType == ImpactChangeType.POOL_OFFBOARDED
            },
        )
    }

    @Test
    fun `manager rejects invalid maintenance intervals`() {
        val pool = createPool()
        val instance = equipmentInstanceRepository.findAllByPool_IdAndStatus(pool.id, EquipmentStatus.ACTIVE).single()

        mockMvc.perform(
            post("/api/manager/instances/${instance.id}/maintenance")
                .with(managerJwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content(maintenanceJson(START, START)),
        ).andExpect(status().isBadRequest)
        assertTrue(impactOutboxEventRepository.findAll().none { it.resourceId == instance.id })
    }

    private fun createPool(
        status: EquipmentPoolStatus = EquipmentPoolStatus.ACTIVE,
        activeInstances: Int = 1,
    ): EquipmentPool {
        val pool = equipmentPoolRepository.saveAndFlush(
            EquipmentPool().apply {
                name = "pool-${UUID.randomUUID()}"
                this.status = status
            },
        )
        repeat(activeInstances) { index ->
            equipmentInstanceRepository.save(
                EquipmentInstance().apply {
                    this.pool = pool
                    name = "instance-$index-${UUID.randomUUID()}"
                },
            )
        }
        return pool
    }

    private fun createReservation(pool: EquipmentPool, owner: UUID, startsAt: Instant, endsAt: Instant): Reservation =
        reservationRepository.saveAndFlush(
            Reservation().apply {
                ownerId = owner
                this.pool = pool
                quantity = 1
                this.startsAt = startsAt
                this.endsAt = endsAt
            },
        )

    private fun request(
        poolId: UUID,
        quantity: Int,
        startsAt: Instant,
        endsAt: Instant,
    ) = CreateReservationRequest(poolId, quantity, startsAt, endsAt)

    private fun requestJson(request: CreateReservationRequest) =
        """{"poolId":"${request.poolId}","quantity":${request.quantity},"startsAt":"${request.startsAt}","endsAt":"${request.endsAt}"}"""

    private fun maintenanceJson(startsAt: Instant, endsAt: Instant) =
        """{"startsAt":"$startsAt","endsAt":"$endsAt","reason":"scheduled maintenance"}"""

    private fun responseId(response: String): UUID =
        UUID.fromString(Regex(""""id":"([^"]+)"""").find(response)!!.groupValues[1])

    private fun userJwt(userId: UUID) = jwt().jwt(
        Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .subject(userId.toString())
            .build(),
    )

    private fun managerJwt() = jwt().jwt(
        Jwt.withTokenValue("manager-token")
            .header("alg", "none")
            .subject(USER_ID.toString())
            .build(),
    ).authorities(SimpleGrantedAuthority("ROLE_inventory_manager"))

    companion object {
        private val USER_ID = UUID.fromString("00000000-0000-4000-8000-000000000001")
        private val OTHER_USER_ID = UUID.fromString("00000000-0000-4000-8000-000000000002")
        private val START = Instant.parse("2026-03-01T10:00:00Z")
        private val END = Instant.parse("2026-03-01T11:00:00Z")
    }
}
