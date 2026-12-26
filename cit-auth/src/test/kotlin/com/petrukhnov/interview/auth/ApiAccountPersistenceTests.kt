package com.petrukhnov.interview.auth

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.test.context.ActiveProfiles
import java.util.UUID

@SpringBootTest(
    properties = [
        "auth.oauth.issuer=http://auth.test",
        "auth.oauth.audience=inventory-api",
        "spring.datasource.url=jdbc:h2:mem:auth-persistence;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
    ],
)
@ActiveProfiles("test")
@Import(TestJwkSourceConfiguration::class)
class ApiAccountPersistenceTests @Autowired constructor(
    private val accounts: ApiAccountRepository,
    private val roles: ApplicationRoleRepository,
    private val accountRoles: ApiAccountRoleRepository,
) {
    @Test
    fun `migration seeds five accounts with expected role distribution and encoded secrets`() {
        assertEquals(5L, accounts.count())
        assertEquals(2L, roles.count())
        val userRole = requireNotNull(roles.findByName("user"))
        val managerRole = requireNotNull(roles.findByName("inventory_manager"))
        assertEquals(3L, accountRoles.countByRoleId(userRole.id))
        assertEquals(2L, accountRoles.countByRoleId(managerRole.id))

        val secrets = mapOf(
            "api-user-1" to "local-user-secret-1",
            "api-user-2" to "local-user-secret-2",
            "api-user-3" to "local-user-secret-3",
            "api-manager-1" to "local-manager-secret-1",
            "api-manager-2" to "local-manager-secret-2",
        )
        val encoder = BCryptPasswordEncoder()
        accounts.findAll().forEach { account ->
            assertTrue(account.enabled)
            assertTrue(account.secretHash.startsWith("$2a$"))
            assertTrue(encoder.matches(secrets.getValue(account.clientId), account.secretHash))
        }
    }

    @Test
    fun `client identifiers are unique`() {
        val existing = accounts.findByClientId("api-user-1")
        assertNotNull(existing)
        val duplicate = ApiAccount().apply {
            id = UUID.randomUUID()
            clientId = "api-user-1"
            secretHash = "not-a-real-secret-hash"
        }

        assertThrows(DataIntegrityViolationException::class.java) {
            accounts.saveAndFlush(duplicate)
        }
    }
}
