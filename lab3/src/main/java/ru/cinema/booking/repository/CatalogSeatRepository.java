package ru.cinema.booking.repository;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class CatalogSeatRepository {
    public record SeatView(Long seatId, Integer rowNumber, Integer seatNumber, String status, BigDecimal price) {}
    private final JdbcClient jdbc;

    public CatalogSeatRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<SeatView> findByScreeningId(long screeningId) {
        return jdbc.sql("""
                SELECT ss.seat_id AS seat_id, s.row_number, s.seat_number, ss.status, ss.price
                FROM screening_seats ss
                JOIN seats s ON s.id = ss.seat_id
                WHERE ss.screening_id = ?
                ORDER BY s.row_number, s.seat_number
                """).param(screeningId).query(SeatView.class).list();
    }

    public boolean screeningExists(long screeningId) {
        return jdbc.sql("SELECT EXISTS(SELECT 1 FROM screenings WHERE id = ?)")
                .param(screeningId).query(Boolean.class).single();
    }
}
