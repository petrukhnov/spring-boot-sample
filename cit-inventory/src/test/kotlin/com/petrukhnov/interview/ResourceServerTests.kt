package com.petrukhnov.interview

import com.petrukhnov.interview.config.resourceServerJwtValidator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.security.authentication.AbstractAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:inventory;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "auth.oauth.issuer=http://auth.test",
        "auth.oauth.audience=inventory-api",
        "auth.oauth.jwk-set-uri=http://localhost:9999/oauth2/jwks",
        "spring.rabbitmq.dynamic=false",
        "management.health.rabbit.enabled=false",
    ],
)
@AutoConfigureMockMvc
@Import(TestJwtConfiguration::class)
class ResourceServerTests @Autowired constructor(
    private val mockMvc: MockMvc,
    private val jwtAuthenticationConverter: JwtAuthenticationConverter,
    private val jwtEncoder: JwtEncoder,
) {
    @Test
    fun `health endpoint is public`() {
        mockMvc.perform(get("/actuator/health"))
            .andExpect(status().isOk)
    }

    @Test
    fun `application routes reject missing and malformed bearer tokens`() {
        mockMvc.perform(get("/api/inventory/items"))
            .andExpect(status().isUnauthorized)

        mockMvc.perform(get("/api/inventory/items").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `expired signed bearer token is rejected`() {
        val expiredAt = Instant.now().minusSeconds(120)
        mockMvc.perform(
            get("/api/inventory/items").header(HttpHeaders.AUTHORIZATION, "Bearer ${signedToken(expiredAt)}"),
        ).andExpect(status().isUnauthorized)
    }

    @Test
    fun `user cannot access manager route`() {
        mockMvc.perform(
            get("/api/manager/items").with(
                jwt().authorities(SimpleGrantedAuthority("ROLE_user")),
            ),
        ).andExpect(status().isForbidden)
    }

    @Test
    fun `roles claim maps to Spring role authorities`() {
        val authentication: AbstractAuthenticationToken = requireNotNull(
            jwtAuthenticationConverter.convert(jwtToken(listOf("user", "inventory_manager"))),
        )

        assertEquals(
            setOf("ROLE_user", "ROLE_inventory_manager"),
            authentication.authorities.mapNotNull { it.authority }.filter { it.startsWith("ROLE_") }.toSet(),
        )
    }

    @Test
    fun `issuer audience and expiration validators reject invalid claims`() {
        val validator = resourceServerJwtValidator("http://auth.test", "inventory-api")

        assertTrue(validator.validate(jwtToken(listOf("user"))).errors.isEmpty())
        assertFalse(validator.validate(jwtToken(listOf("user"), issuer = "http://wrong.test")).errors.isEmpty())
        assertFalse(validator.validate(jwtToken(listOf("user"), audience = "other-api")).errors.isEmpty())
        assertFalse(
            validator.validate(jwtToken(listOf("user"), expiresAt = Instant.now().minusSeconds(120))).errors.isEmpty(),
        )
    }

    private fun jwtToken(
        roles: List<String>,
        issuer: String = "http://auth.test",
        audience: String = "inventory-api",
        expiresAt: Instant = Instant.now().plusSeconds(60),
    ): Jwt {
        val now = Instant.now()
        val issuedAt = if (expiresAt.isAfter(now)) now.minusSeconds(1) else expiresAt.minusSeconds(1)
        return Jwt.withTokenValue("test-token")
            .header("alg", "RS256")
            .issuer(issuer)
            .subject("00000000-0000-4000-8000-000000000001")
            .audience(listOf(audience))
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim("roles", roles)
            .build()
    }

    private fun signedToken(expiresAt: Instant): String {
        val claims = JwtClaimsSet.builder()
            .issuer("http://auth.test")
            .subject("00000000-0000-4000-8000-000000000001")
            .audience(listOf("inventory-api"))
            .issuedAt(expiresAt.minusSeconds(30))
            .expiresAt(expiresAt)
            .claim("roles", listOf("user"))
            .build()
        val header = JwsHeader.with(SignatureAlgorithm.RS256).keyId("resource-test-key").build()
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }
}