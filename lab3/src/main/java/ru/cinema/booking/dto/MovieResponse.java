package ru.cinema.booking.dto;

public record MovieResponse(
    Long id, 
    String title, 
    Integer duration
) {}
