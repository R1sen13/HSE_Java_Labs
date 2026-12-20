package ru.cinema.booking.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;

@Service
public class BookingAttemptServiceImpl implements BookingAttemptService {
    private final JdbcClient jdbcClient;

    public BookingAttemptServiceImpl(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    @Transactional
    public void recordSuccess(Long userId, Long screeningId) {
        jdbcClient.sql("""
                INSERT INTO booking_attempts (
                    user_id,
                    screening_id,
                    result,
                    failure_reason,
                    created_at
                )
                VALUES (?, ?, 'SUCCESS', NULL, ?)
                """)
                .params(userId, screeningId, Timestamp.from(java.time.Instant.now()))
                .update();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(Long userId, Long screeningId, String reason) {
        jdbcClient.sql("""
                INSERT INTO booking_attempts (
                    user_id,
                    screening_id,
                    result,
                    failure_reason,
                    created_at
                )
                VALUES (
                    CASE WHEN EXISTS (SELECT 1 FROM users WHERE id = ?) THEN ? ELSE NULL END,
                    CASE WHEN EXISTS (SELECT 1 FROM screenings WHERE id = ?) THEN ? ELSE NULL END,
                    'FAILED',
                    ?,
                    ?
                )
                """)
                .params(
                        userId, userId,
                        screeningId, screeningId,
                        reason,
                        Timestamp.from(java.time.Instant.now())
                )
                .update();
    }
}
