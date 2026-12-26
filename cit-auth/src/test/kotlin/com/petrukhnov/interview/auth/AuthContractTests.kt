package com.petrukhnov.interview.auth

import com.fasterxml.jackson.databind.ObjectMapper
import com.networknt.schema.JsonSchema
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.nio.charset.StandardCharsets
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
class AuthContractTests @Autowired constructor(
    private val mockMvc: MockMvc,
) {
    private val objectMapper = ObjectMapper()
    private val schemaFactory = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)

    @Test
    fun `issued access token conforms to auth contract`() {
        val response = mockMvc.perform(
            post("/oauth2/token")
                .header(HttpHeaders.AUTHORIZATION, basicAuthentication("api-user-1", "local-user-secret-1"))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .param("grant_type", "client_credentials")
                .param("scope", "api"),
        ).andExpect(status().isOk)
            .andReturn().response.contentAsString

        assertConforms("auth-token-response-v1.schema.json", response)
    }

    @Test
    fun `published authorization server metadata conforms to auth contract`() {
        val response = mockMvc.perform(get("/.well-known/oauth-authorization-server"))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString

        assertConforms("auth-server-metadata-v1.schema.json", response)
    }

    @Test
    fun `published signing keys conform to auth contract`() {
        val response = mockMvc.perform(get("/oauth2/jwks"))
            .andExpect(status().isOk)
            .andReturn().response.contentAsString

        assertConforms("auth-jwks-v1.schema.json", response)
    }

    private fun assertConforms(schemaFile: String, json: String) {
        val schema = loadSchema(schemaFile)
        val violations = schema.validate(objectMapper.readTree(json))
        assertTrue(violations.isEmpty(), violations.joinToString { it.message })
    }

    private fun loadSchema(schemaFile: String): JsonSchema = schemaFactory.getSchema(
        requireNotNull(javaClass.getResourceAsStream("/$schemaFile")),
    )

    private fun basicAuthentication(clientId: String, secret: String): String {
        val value = "$clientId:$secret".toByteArray(StandardCharsets.UTF_8)
        return "Basic ${Base64.getEncoder().encodeToString(value)}"
    }
}
