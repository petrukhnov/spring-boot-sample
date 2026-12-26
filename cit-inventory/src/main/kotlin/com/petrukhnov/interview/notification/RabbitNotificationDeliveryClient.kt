package com.petrukhnov.interview.notification

import java.util.concurrent.TimeUnit
import org.springframework.amqp.core.MessageDeliveryMode
import org.springframework.amqp.rabbit.connection.CorrelationData
import org.springframework.amqp.rabbit.core.RabbitTemplate
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class RabbitNotificationDeliveryClient(
    private val rabbitTemplate: RabbitTemplate,
    private val objectMapper: ObjectMapper,
    @Value("\${notification.delivery.queue:notification-delivery}") private val queueName: String,
    @Value("\${notification.delivery.confirm-timeout-ms:5000}") private val confirmTimeoutMs: Long,
) : NotificationDeliveryClient {
    override fun deliver(request: NotificationDeliveryRequest) {
        val correlationData = CorrelationData(request.notificationId.toString())
        rabbitTemplate.convertAndSend(
            "",
            queueName,
            objectMapper.writeValueAsString(request),
            { message ->
                message.messageProperties.deliveryMode = MessageDeliveryMode.PERSISTENT
                message
            },
            correlationData,
        )

        val confirm = correlationData.future.get(confirmTimeoutMs, TimeUnit.MILLISECONDS)
        check(confirm.ack()) { confirm.reason() ?: "RabbitMQ rejected notification delivery" }
        check(correlationData.returned == null) { "RabbitMQ could not route notification delivery" }
    }
}
