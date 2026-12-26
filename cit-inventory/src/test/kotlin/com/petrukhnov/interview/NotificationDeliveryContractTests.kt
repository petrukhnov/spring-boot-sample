package com.petrukhnov.interview

import com.fasterxml.jackson.databind.ObjectMapper
import com.networknt.schema.JsonSchemaFactory
import com.networknt.schema.SpecVersion
import com.petrukhnov.interview.notification.NotificationDeliveryRequest
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NotificationDeliveryContractTests {
    private val objectMapper = ObjectMapper()
    private val schema = JsonSchemaFactory.getInstance(SpecVersion.VersionFlag.V202012)
        .getSchema(requireNotNull(javaClass.getResourceAsStream("/notification-delivery-v1.schema.json")))

    @Test
    fun `serialized delivery request conforms to notification contract`() {
        val request = NotificationDeliveryRequest(
            notificationId = UUID.fromString("00000000-0000-4000-8000-000000000001"),
            userId = UUID.fromString("00000000-0000-4000-8000-000000000002"),
            title = "Maintenance",
            message = "Equipment is unavailable",
        )

        val violations = schema.validate(objectMapper.readTree(objectMapper.writeValueAsString(request)))

        assertTrue(violations.isEmpty(), violations.joinToString { it.message })
    }
}
