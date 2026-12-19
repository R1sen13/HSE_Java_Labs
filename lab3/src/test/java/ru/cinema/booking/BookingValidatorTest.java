package ru.cinema.booking;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.cinema.booking.dto.CreateReservationRequest;
import ru.cinema.booking.exception.BookingException;
import ru.cinema.booking.repository.BookingRepository.Seat;
import ru.cinema.booking.service.BookingValidator;

import static org.junit.jupiter.api.Assertions.*;

class BookingValidatorTest {
    private final BookingValidator validator = new BookingValidator();

    @Test
    void rejectsEmptyAndDuplicateIds() {
        assertThrows(BookingException.class, () ->
                validator.validateRequest(new CreateReservationRequest(1L, 10L, List.of())));
        assertThrows(BookingException.class, () ->
                validator.validateRequest(new CreateReservationRequest(1L, 10L, List.of(1L, 1L))));
    }

    @Test
    void checksNumbersInsteadOfIds() {
        var first = new Seat(10, 1, 1, "AVAILABLE", BigDecimal.TEN);
        var next = new Seat(23, 1, 2, "AVAILABLE", BigDecimal.TEN);
        var gap = new Seat(11, 1, 3, "AVAILABLE", BigDecimal.TEN);
        var otherRow = new Seat(12, 2, 2, "AVAILABLE", BigDecimal.TEN);
        var unavailable = new Seat(13, 1, 2, "HELD", BigDecimal.TEN);

        validator.validateSeats(List.of(next, first), 2);
        assertThrows(BookingException.class, () -> validator.validateSeats(List.of(first, gap), 2));
        assertThrows(BookingException.class, () -> validator.validateSeats(List.of(first, otherRow), 2));
        assertThrows(BookingException.class, () -> validator.validateSeats(List.of(first), 2));
        assertThrows(BookingException.class, () -> validator.validateSeats(List.of(first, unavailable), 2));
    }
}
