package com.petrukhnov.interview.auth

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.Base64

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:auth;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "auth.oauth.issuer=http://auth.test",
        "auth.oauth.audience=inventory-api",
    ],
)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestJwkSourceConfiguration::class)
class AuthorizationServerTests @Autowired constructor(
    private val mockMvc: MockMvc,
    private val jwtDecoder: JwtDecoder,
    private val accounts: ApiAccountRepository,
) {
    @Test
    fun `client credentials issue JWT with stable subject roles issuer audience and expiration`() {
        val userToken = requestToken("api-user-1", "local-user-secret-1")
        val userJwt = jwtDecoder.decode(userToken)
        assertEquals("00000000-0000-4000-8000-000000000001", userJwt.subject)
        assertEquals(listOf("user"), userJwt.getClaimAsStringList("roles"))
        assertEquals("http://auth.test", userJwt.issuer.toString())
        assertEquals(listOf("inventory-api"), userJwt.audience)
        assertNotNull(userJwt.issuedAt)
        assertTrue(userJwt.expiresAt!!.isAfter(Instant.now()))

        val managerToken = requestToken("api-manager-1", "local-manager-secret-1")
        assertEquals(listOf("inventory_manager"), jwtDecoder.decode(managerToken).getClaimAsStringList("roles"))
    }

    @Test
    fun `jwks and authorization server metadata are published`() {
        mockMvc.perform(get("/oauth2/jwks"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.keys[0].kid").value("auth-test-key"))

        mockMvc.perform(get("/.well-known/oauth-authorization-server"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.issuer").value("http://auth.test"))
            .andExpect(jsonPath("$.jwks_uri").value("http://auth.test/oauth2/jwks"))
    }

    @Test
    fun `unknown client invalid secret disabled client and registration are rejected`() {
        requestToken("unknown-client", "not-a-secret", expectedStatus = 401)
        requestToken("api-user-1", "wrong-secret", expectedStatus = 401)

        val account = requireNotNull(accounts.findByClientId("api-user-2"))
        account.enabled = false
        accounts.saveAndFlush(account)
        try {
            requestToken("api-user-2", "local-user-secret-2", expectedStatus = 401)
        } finally {
            account.enabled = true
            accounts.saveAndFlush(account)
        }

        mockMvc.perform(post("/connect/register").contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isForbidden)
    }

    private fun requestToken(clientId: String, secret: String, expectedStatus: Int = 200): String {
        val result = mockMvc.perform(
            post("/oauth2/token")
                .header(HttpHeaders.AUTHORIZATION, basicAuthentication(clientId, secret))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "client_credentials")
                .param("scope", "api"),
        ).andExpect(status().`is`(expectedStatus))

        return if (expectedStatus == 200) {
            com.jayway.jsonpath.JsonPath.read<String>(result.andReturn().response.contentAsString, "$.access_token")
        } else {
            ""
        }
    }

    private fun basicAuthentication(clientId: String, secret: String): String {
        val value = "$clientId:$secret".toByteArray(StandardCharsets.UTF_8)
        return "Basic ${Base64.getEncoder().encodeToString(value)}"
    }
}
