package ru.cinema.booking.dto;

import java.util.Map;

public record StatisticsResponse(
        long totalAttempts,
        long successfulAttempts,
        long failedAttempts,
        double successRate,
        Map<String, Long> failureReasons,
        long heldSeats,
        long soldSeats,
        long expiredReservations
) {}
