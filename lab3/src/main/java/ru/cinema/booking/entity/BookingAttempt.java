package ru.cinema.booking.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "booking_attempts")
public class BookingAttempt {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long screeningId;
    @Enumerated(EnumType.STRING)
    private AttemptResult result;
    private String failureReason;
    private Instant createdAt;

    public Long getId() { return id; }

    public Long getUserId() { return userId; }

    public Long getScreeningId() { return screeningId; }

    public AttemptResult getResult() { return result; }

    public String getFailureReason() { return failureReason; }

    public Instant getCreatedAt() { return createdAt; }
}
