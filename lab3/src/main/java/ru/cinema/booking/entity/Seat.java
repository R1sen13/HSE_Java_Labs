package ru.cinema.booking.entity;

import jakarta.persistence.*;

@Entity @Table(name="seats")
public class Seat {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="hall_id", nullable=false) private Long hallId;
    @Column(name="row_number", nullable=false) private Integer rowNumber;
    @Column(name="seat_number", nullable=false) private Integer seatNumber;
    protected Seat() {}
    public Long getId(){return id;} public Long getHallId(){return hallId;} public Integer getRowNumber(){return rowNumber;} public Integer getSeatNumber(){return seatNumber;}
}
