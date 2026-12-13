package ru.cinema.booking.exception;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.cinema.booking.controller.ReservationController;

@RestControllerAdvice(assignableTypes = ReservationController.class)
public class BookingExceptionHandler {

    @ExceptionHandler(BookingException.class)
    public ResponseEntity<Map<String, String>> handle(BookingException error) {
        int status = switch (error.getCode()) {
            case "INVALID_REQUEST", "INVALID_SEATS", "DUPLICATE_SEATS", "NON_ADJACENT_SEATS" -> 400;
            case "RESERVATION_FORBIDDEN" -> 403;
            case "NOT_FOUND" -> 404;
            default -> 409;
        };
        return ResponseEntity.status(status).body(Map.of(
                "error", error.getCode(), "message", error.getMessage()));
    }
}
