package com.petrukhnov.interview.notification

import org.springframework.amqp.core.Queue
import org.springframework.amqp.core.QueueBuilder
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration(proxyBeanMethods = false)
class NotificationDeliveryQueueConfiguration {
    @Bean
    fun rabbitNotificationDeliveryQueue(
        @Value("\${notification.delivery.queue:notification-delivery}") queueName: String,
    ): Queue = QueueBuilder.durable(queueName).build()
}