package ru.cinema.booking.exception;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.cinema.booking.controller.CatalogController;

@RestControllerAdvice(assignableTypes = CatalogController.class)
public class CatalogExceptionHandler {
    @ExceptionHandler(BookingException.class)
    public ResponseEntity<Map<String, String>> handle(BookingException error) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                "error", error.getCode(), "message", error.getMessage()));
    }
}
