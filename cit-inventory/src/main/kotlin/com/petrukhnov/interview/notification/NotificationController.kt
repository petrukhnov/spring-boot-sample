package com.petrukhnov.interview.notification

import com.petrukhnov.interview.notification.UserNotificationService
import java.util.UUID
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/notifications")
class NotificationController(private val userNotificationService: UserNotificationService) {
    @GetMapping
    fun list(@AuthenticationPrincipal jwt: Jwt): List<NotificationResponse> =
        userNotificationService.notifications(UUID.fromString(jwt.subject))
}
