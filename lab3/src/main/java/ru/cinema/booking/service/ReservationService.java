package ru.cinema.booking.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.cinema.booking.dto.ReservationResponse;
import ru.cinema.booking.exception.BookingException;
import ru.cinema.booking.repository.BookingRepository;
import ru.cinema.booking.repository.BookingRepository.Item;
import ru.cinema.booking.repository.BookingRepository.Reservation;

@Service
@Transactional
public class ReservationService {
    private final BookingRepository repository;

    public ReservationService(BookingRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ReservationResponse getById(long id, long userId) {
        var reservation = owned(id, userId, false);
        return response(id, reservation.status(), reservation.expiresAt(), repository.items(id));
    }

    public ReservationResponse confirmPayment(long id, long userId) {
        var reservation = owned(id, userId, true);
        var items = repository.items(id);
        if (!"PAID".equals(reservation.status())) {
            Instant now = lockActive(id, reservation, items.size());
            repository.pay(id, now);
        }
        return response(id, "PAID", reservation.expiresAt(), items);
    }

    public ReservationResponse cancel(long id, long userId) {
        var reservation = owned(id, userId, true);
        var items = repository.items(id);
        lockActive(id, reservation, items.size());
        repository.release(id, "CANCELLED");
        return response(id, "CANCELLED", reservation.expiresAt(), items);
    }

    public void expire(long id) {
        var reservation = repository.find(id, true);
        if (!"HELD".equals(reservation.status())) {
            return;
        }
        repository.lockHeldSeats(id, repository.items(id).size());
        if (!Instant.now().isBefore(reservation.expiresAt())) {
            repository.release(id, "EXPIRED");
        }
    }

    private Reservation owned(long id, long userId, boolean lock) {
        var reservation = repository.find(id, lock);
        if (reservation.userId() != userId) {
            throw new BookingException("RESERVATION_FORBIDDEN", "Бронь принадлежит другому пользователю");
        }
        return reservation;
    }

    private Instant lockActive(long id, Reservation reservation, int count) {
        if ("EXPIRED".equals(reservation.status())) {
            throw new BookingException("RESERVATION_EXPIRED", "Срок брони истёк");
        }
        if (!"HELD".equals(reservation.status())) {
            throw new BookingException("INVALID_RESERVATION_STATUS", "Бронь уже закрыта");
        }
        repository.lockHeldSeats(id, count);
        Instant now = Instant.now();
        if (!now.isBefore(reservation.expiresAt())) {
            throw new BookingException("RESERVATION_EXPIRED", "Срок брони истёк");
        }
        return now;
    }

    static ReservationResponse response(long id, String status, Instant expiresAt, List<Item> items) {
        var ids = new ArrayList<Long>();
        BigDecimal total = BigDecimal.ZERO;
        for (Item item : items) {
            ids.add(item.seatId());
            total = total.add(item.price());
        }
        return new ReservationResponse(id, status, expiresAt, ids, total);
    }
}
