package ru.cinema.booking.service;

public interface BookingAttemptService {
    void recordSuccess(Long userId, Long screeningId);
    void recordFailure(Long userId, Long screeningId, String reason);
}
