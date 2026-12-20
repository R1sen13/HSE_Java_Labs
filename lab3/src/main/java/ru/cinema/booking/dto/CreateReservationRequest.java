package ru.cinema.booking.dto;

import java.util.List;

public record CreateReservationRequest(
        Long userId,
        Long screeningId,
        List<Long> seatIds
) {}
