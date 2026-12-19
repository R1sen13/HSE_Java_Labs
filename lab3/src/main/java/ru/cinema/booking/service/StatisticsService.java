package ru.cinema.booking.service;

import org.springframework.stereotype.Service;
import ru.cinema.booking.dto.StatisticsResponse;
import ru.cinema.booking.repository.StatisticsRepository;

@Service
public class StatisticsService {
    private final StatisticsRepository repository;

    public StatisticsService(StatisticsRepository repository) {
        this.repository = repository;
    }

    public StatisticsResponse getStatistics() {
        var attempts = repository.attemptSummary();
        double successRate = attempts.total() == 0
                ? 0.0
                : attempts.successful() * 100.0 / attempts.total();

        return new StatisticsResponse(
                attempts.total(),
                attempts.successful(),
                attempts.failed(),
                successRate,
                repository.failureReasons(),
                repository.countSeats("HELD"),
                repository.countSeats("SOLD"),
                repository.countExpiredReservations());
    }
}
