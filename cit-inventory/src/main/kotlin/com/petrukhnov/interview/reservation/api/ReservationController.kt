package com.petrukhnov.interview.reservation.api

import com.petrukhnov.interview.reservation.service.ReservationService
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/reservations")
class ReservationController(private val reservationService: ReservationService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @AuthenticationPrincipal jwt: Jwt,
        @RequestBody request: CreateReservationRequest,
    ): ReservationResponse = reservationService.createReservation(jwt.subjectId(), request)

    @GetMapping
    fun list(@AuthenticationPrincipal jwt: Jwt): List<ReservationResponse> =
        reservationService.reservations(jwt.subjectId())

    @DeleteMapping("/{reservationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun cancel(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable reservationId: UUID,
    ) = reservationService.cancelReservation(reservationId, jwt.subjectId())
}

private fun Jwt.subjectId(): UUID = UUID.fromString(subject)
