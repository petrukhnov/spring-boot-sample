package com.petrukhnov.interview.notification

import org.slf4j.LoggerFactory
import org.springframework.amqp.rabbit.annotation.RabbitListener
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper

@Component
class NotificationQueueListener(
    private val objectMapper: ObjectMapper,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @RabbitListener(queues = ["\${notification.delivery.queue:notification-delivery}"])
    fun receive(payload: String) {
        val notification = objectMapper.readValue(payload, NotificationMessage::class.java)
        logger.info("Received notification: {}", notification)
    }
}