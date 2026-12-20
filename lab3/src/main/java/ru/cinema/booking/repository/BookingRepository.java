package ru.cinema.booking.repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.cinema.booking.exception.BookingException;

@Repository
public class BookingRepository {
    public record Seat(long id, int rowNumber, int seatNumber, String status, BigDecimal price) {}
    public record Reservation(long userId, String status, Instant expiresAt) {}
    public record Item(long seatId, BigDecimal price) {}

    private final JdbcClient db;

    public BookingRepository(JdbcClient db) {
        this.db = db;
    }

    public void checkUserAndScreening(long userId, long screeningId) {
        boolean found = db.sql("""
                SELECT EXISTS(SELECT FROM users WHERE id = ?)
                   AND EXISTS(SELECT FROM screenings WHERE id = ?)
                """).params(userId, screeningId).query(Boolean.class).single();
        if (!found) {
            throw new BookingException("NOT_FOUND", "Пользователь или сеанс не найден");
        }
    }

    public List<Seat> lockSeats(long screeningId, List<Long> ids) {
        return db.sql("""
                SELECT s.seat_id AS id, p.row_number, p.seat_number, s.status, s.price
                FROM screening_seats s JOIN seats p ON p.id = s.seat_id
                WHERE s.screening_id = :screening AND s.seat_id IN (:ids)
                ORDER BY s.seat_id FOR UPDATE OF s
                """).param("screening", screeningId).param("ids", ids).query(Seat.class).list();
    }

    public long create(long userId, long screeningId, Instant now, Instant expiresAt) {
        return db.sql("""
                INSERT INTO reservations(user_id, screening_id, status, created_at, expires_at)
                VALUES (?, ?, 'HELD', ?, ?) RETURNING id
                """).params(userId, screeningId, Timestamp.from(now), Timestamp.from(expiresAt))
                .query(Long.class).single();
    }

    public void hold(long reservationId, long screeningId, Seat seat) {
        db.sql("INSERT INTO reservation_items(reservation_id, seat_id, price) VALUES (?, ?, ?)")
                .params(reservationId, seat.id(), seat.price()).update();
        db.sql("""
                UPDATE screening_seats SET status = 'HELD', reservation_id = ?
                WHERE screening_id = ? AND seat_id = ?
                """).params(reservationId, screeningId, seat.id()).update();
    }

    public Reservation find(long id, boolean lock) {
        String sql = "SELECT user_id, status, expires_at FROM reservations WHERE id = ?";
        if (lock) {
            sql += " FOR UPDATE";
        }
        return db.sql(sql).param(id).query((rs, row) -> new Reservation(
                rs.getLong("user_id"), rs.getString("status"), rs.getTimestamp("expires_at").toInstant()))
                .optional().orElseThrow(() -> new BookingException("NOT_FOUND", "Бронь не найдена"));
    }

    public List<Item> items(long id) {
        return db.sql("SELECT seat_id, price FROM reservation_items WHERE reservation_id = ? ORDER BY seat_id")
                .param(id).query(Item.class).list();
    }

    public void lockHeldSeats(long id, int expected) {
        var ids = db.sql("""
                SELECT s.seat_id FROM screening_seats s
                JOIN reservations r ON r.screening_id = s.screening_id AND r.id = s.reservation_id
                JOIN reservation_items i ON i.reservation_id = r.id AND i.seat_id = s.seat_id
                WHERE r.id = ? AND s.status = 'HELD'
                ORDER BY s.seat_id FOR UPDATE OF s
                """).param(id).query(Long.class).list();
        if (expected == 0 || ids.size() != expected) {
            throw new BookingException("INVALID_RESERVATION_STATUS", "Состав брони изменился");
        }
    }

    public void pay(long id, Instant now) {
        db.sql("UPDATE reservations SET status = 'PAID', paid_at = ? WHERE id = ?")
                .params(Timestamp.from(now), id).update();
        db.sql("UPDATE screening_seats SET status = 'SOLD' WHERE reservation_id = ?")
                .param(id).update();
    }

    public void release(long id, String status) {
        db.sql("UPDATE reservations SET status = ? WHERE id = ?").params(status, id).update();
        db.sql("UPDATE screening_seats SET status = 'AVAILABLE', reservation_id = NULL WHERE reservation_id = ?")
                .param(id).update();
    }

    public List<Long> expiredIds(Instant now) {
        return db.sql("SELECT id FROM reservations WHERE status = 'HELD' AND expires_at <= ?")
                .param(Timestamp.from(now)).query(Long.class).list();
    }
}
