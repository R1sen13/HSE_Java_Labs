package ru.cinema.booking.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "screening_seats")
public class ScreeningSeat {
    @EmbeddedId
    private ScreeningSeatId id;
    private Long hallId;
    @Enumerated(EnumType.STRING)
    private SeatStatus status;
    @Column(precision = 10, scale = 2)
    private BigDecimal price;
    private Long reservationId;

    public ScreeningSeatId getId() { return id; }

    public Long getHallId() { return hallId; }

    public SeatStatus getStatus() { return status; }

    public BigDecimal getPrice() { return price; }

    public Long getReservationId() { return reservationId; }
}
