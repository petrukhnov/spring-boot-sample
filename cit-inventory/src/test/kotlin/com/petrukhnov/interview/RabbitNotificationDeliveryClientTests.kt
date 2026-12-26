package com.petrukhnov.interview

import com.petrukhnov.interview.notification.NotificationDeliveryRequest
import com.petrukhnov.interview.notification.RabbitNotificationDeliveryClient
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.springframework.amqp.core.Message
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.core.MessagePostProcessor
import org.springframework.amqp.core.MessageProperties
import org.springframework.amqp.rabbit.connection.CorrelationData
import org.springframework.amqp.rabbit.core.RabbitTemplate
import tools.jackson.databind.ObjectMapper

class RabbitNotificationDeliveryClientTests {
    @Test
    fun `publishes persistent message and waits for broker confirmation`() {
        val rabbitTemplate = Mockito.mock(RabbitTemplate::class.java)
        val published = AtomicReference<Message>()
        var exchange: String? = null
        var routingKey: String? = null
        var payload: String? = null

        Mockito.doAnswer { invocation ->
            exchange = invocation.getArgument(0)
            routingKey = invocation.getArgument(1)
            payload = invocation.getArgument(2)
            val postProcessor = invocation.getArgument<MessagePostProcessor>(3)
            published.set(postProcessor.postProcessMessage(Message(byteArrayOf(), MessageProperties())))
            invocation.getArgument<CorrelationData>(4).future.complete(CorrelationData.Confirm(true, null))
            null
        }.`when`(rabbitTemplate).convertAndSend(
            Mockito.eq(""),
            Mockito.eq("notification-delivery"),
            Mockito.any(String::class.java),
            Mockito.any(MessagePostProcessor::class.java),
            Mockito.any(CorrelationData::class.java),
        )

        client(rabbitTemplate).deliver(request())

        assertEquals("", exchange)
        assertEquals("notification-delivery", routingKey)
        assertEquals("00000000-0000-4000-8000-000000000001", ObjectMapper().readTree(payload).get("notificationId").asString())
        assertEquals(MessageDeliveryMode.PERSISTENT, published.get().messageProperties.deliveryMode)
    }

    @Test
    fun `broker nack fails delivery so the outbox can retry`() {
        val rabbitTemplate = Mockito.mock(RabbitTemplate::class.java)
        Mockito.doAnswer { invocation ->
            invocation.getArgument<CorrelationData>(4).future.complete(CorrelationData.Confirm(false, "broker nack"))
            null
        }.`when`(rabbitTemplate).convertAndSend(
            Mockito.eq(""),
            Mockito.eq("notification-delivery"),
            Mockito.any(String::class.java),
            Mockito.any(MessagePostProcessor::class.java),
            Mockito.any(CorrelationData::class.java),
        )

        assertThrows(IllegalStateException::class.java) {
            client(rabbitTemplate).deliver(request())
        }
    }

    private fun client(rabbitTemplate: RabbitTemplate) = RabbitNotificationDeliveryClient(
        rabbitTemplate = rabbitTemplate,
        objectMapper = ObjectMapper(),
        queueName = "notification-delivery",
        confirmTimeoutMs = 1000,
    )

    private fun request() = NotificationDeliveryRequest(
        notificationId = UUID.fromString("00000000-0000-4000-8000-000000000001"),
        userId = UUID.fromString("00000000-0000-4000-8000-000000000002"),
        title = "Maintenance",
        message = "Equipment is unavailable",
    )
}