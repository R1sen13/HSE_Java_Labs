package ru.cinema.booking.dto;
import java.math.BigDecimal;

public record SeatResponse(
    Long seatId, 
    Integer rowNumber, 
    Integer seatNumber, 
    String status, 
    BigDecimal price
) {}
