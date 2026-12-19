package ru.cinema.booking.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "reservation_items")
public class ReservationItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long reservationId;
    private Long seatId;
    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    public Long getId() { return id; }

    public Long getReservationId() { return reservationId; }

    public Long getSeatId() { return seatId; }

    public BigDecimal getPrice() { return price; }
}
