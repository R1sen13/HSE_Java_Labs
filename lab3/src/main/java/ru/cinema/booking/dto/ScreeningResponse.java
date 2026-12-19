package ru.cinema.booking.dto;
import java.time.Instant;

public record ScreeningResponse(
    Long id, 
    Long movieId, 
    Long hallId, 
    Instant startTime,
    String format
) {}
