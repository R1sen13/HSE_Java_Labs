package ru.cinema.booking.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "reservations")
public class Reservation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long screeningId;
    @Enumerated(EnumType.STRING)
    private ReservationStatus status;
    private Instant createdAt;
    private Instant expiresAt;
    private Instant paidAt;

    public Long getId() { return id; }

    public Long getUserId() { return userId; }

    public Long getScreeningId() { return screeningId; }

    public ReservationStatus getStatus() { return status; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getExpiresAt() { return expiresAt; }

    public Instant getPaidAt() { return paidAt; }
}
