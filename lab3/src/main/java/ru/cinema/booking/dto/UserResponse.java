package ru.cinema.booking.dto;

public record UserResponse(
    Long id, 
    String username, 
    String email
) {}
