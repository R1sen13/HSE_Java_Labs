package ru.cinema.booking.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.cinema.booking.dto.CreateReservationRequest;
import ru.cinema.booking.dto.ReservationResponse;
import ru.cinema.booking.service.BookingService;
import ru.cinema.booking.service.ReservationService;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final BookingService bookingService;
    private final ReservationService reservationService;

    public ReservationController(BookingService bookingService, ReservationService reservationService) {
        this.bookingService = bookingService;
        this.reservationService = reservationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse create(@RequestBody CreateReservationRequest request) {
        return bookingService.createReservation(request);
    }

    @GetMapping("/{id}")
    public ReservationResponse getById(@PathVariable("id") long id,
            @RequestHeader("X-User-Id") long userId) {
        return reservationService.getById(id, userId);
    }

    @PostMapping("/{id}/confirm-payment")
    public ReservationResponse confirmPayment(@PathVariable("id") long id,
            @RequestHeader("X-User-Id") long userId) {
        return reservationService.confirmPayment(id, userId);
    }

    @PostMapping("/{id}/cancel")
    public ReservationResponse cancel(@PathVariable("id") long id,
            @RequestHeader("X-User-Id") long userId) {
        return reservationService.cancel(id, userId);
    }
}
