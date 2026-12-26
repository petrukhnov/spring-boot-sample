package com.petrukhnov.interview.notification

fun interface NotificationDeliveryClient {
    fun deliver(request: NotificationDeliveryRequest)
}
