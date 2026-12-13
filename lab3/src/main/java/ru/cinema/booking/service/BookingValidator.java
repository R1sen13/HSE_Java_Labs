package ru.cinema.booking.service;

import java.util.HashSet;
import java.util.List;
import org.springframework.stereotype.Component;
import ru.cinema.booking.repository.BookingRepository.Seat;

import ru.cinema.booking.dto.CreateReservationRequest;
import ru.cinema.booking.exception.BookingException;

@Component
public class BookingValidator {

    public void validateRequest(CreateReservationRequest request) {
        if (request == null || request.userId() == null || request.screeningId() == null) {
            throw new BookingException("INVALID_REQUEST", "Укажите пользователя и сеанс");
        }

        var seatIds = request.seatIds();
        if (seatIds == null || seatIds.isEmpty()) {
            throw new BookingException("INVALID_SEATS", "Выберите хотя бы одно место");
        }

        var seen = new HashSet<Long>();
        for (Long id : seatIds) {
            if (id == null) {
                throw new BookingException("INVALID_SEATS", "Отсутствует ID места");
            }
            if (!seen.add(id)) {
                throw new BookingException("DUPLICATE_SEATS", "Место выбрано дважды");
            }
        }
    }

    public void validateSeats(List<Seat> seats, int requested) {
        if (seats.isEmpty() || seats.size() != requested) {
            throw new BookingException("INVALID_SEATS", "Места не принадлежат сеансу");
        }

        int row = seats.getFirst().rowNumber();
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (Seat seat : seats) {
            if (seat.rowNumber() != row) {
                throw new BookingException("NON_ADJACENT_SEATS", "Выберите один ряд");
            }
            if (!"AVAILABLE".equals(seat.status())) {
                throw new BookingException("SEAT_UNAVAILABLE", "Одно из мест уже занято");
            }
            min = Math.min(min, seat.seatNumber());
            max = Math.max(max, seat.seatNumber());
        }
        if (max - min + 1 != requested) {
            throw new BookingException("NON_ADJACENT_SEATS", "Выберите места подряд");
        }
    }
}
