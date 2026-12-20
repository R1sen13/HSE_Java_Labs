package ru.cinema.booking.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ReservationResponse(
        Long reservationId,
        String status,
        Instant expiresAt,
        List<Long> seatIds,
        BigDecimal totalAmount
) {}
