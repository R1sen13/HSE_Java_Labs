package ru.cinema.booking.repository;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class StatisticsRepository {
    public record AttemptSummary(long total, long successful, long failed) {}

    private final JdbcClient jdbc;

    public StatisticsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public AttemptSummary attemptSummary() {
        return jdbc.sql("""
                SELECT COUNT(*) AS total,
                       COUNT(*) FILTER (WHERE result = 'SUCCESS') AS successful,
                       COUNT(*) FILTER (WHERE result = 'FAILED') AS failed
                FROM booking_attempts
                """)
                .query((rs, row) -> new AttemptSummary(
                        rs.getLong("total"),
                        rs.getLong("successful"),
                        rs.getLong("failed")))
                .single();
    }

    public Map<String, Long> failureReasons() {
        var reasons = new LinkedHashMap<String, Long>();
        jdbc.sql("""
                SELECT failure_reason, COUNT(*) AS amount
                FROM booking_attempts
                WHERE result = 'FAILED' AND failure_reason IS NOT NULL
                GROUP BY failure_reason
                ORDER BY failure_reason
                """)
                .query((rs, row) -> Map.entry(rs.getString("failure_reason"), rs.getLong("amount")))
                .list()
                .forEach(entry -> reasons.put(entry.getKey(), entry.getValue()));
        return reasons;
    }

    public long countSeats(String status) {
        return jdbc.sql("SELECT COUNT(*) FROM screening_seats WHERE status = ?")
                .param(status)
                .query(Long.class)
                .single();
    }

    public long countExpiredReservations() {
        return jdbc.sql("SELECT COUNT(*) FROM reservations WHERE status = 'EXPIRED'")
                .query(Long.class)
                .single();
    }
}
