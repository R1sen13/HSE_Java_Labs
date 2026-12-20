package ru.cinema.booking;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.*;
import javax.sql.DataSource;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import ru.cinema.booking.dto.CreateReservationRequest;
import ru.cinema.booking.dto.ReservationResponse;
import ru.cinema.booking.exception.BookingException;
import ru.cinema.booking.scheduler.ReservationScheduler;
import ru.cinema.booking.service.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "booking.expiration-check-ms=3600000")
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Timeout(30)
class BookingIntegrationTest {
    @TestConfiguration
    static class Database {
        @Bean
        EmbeddedPostgres postgres() throws IOException {
            return EmbeddedPostgres.start();
        }

        @Bean
        DataSource dataSource(EmbeddedPostgres postgres) {
            return postgres.getPostgresDatabase();
        }
    }

    @Autowired JdbcTemplate db;
    @Autowired BookingService booking;
    @Autowired ReservationService reservations;
    @Autowired ReservationScheduler scheduler;
    @Autowired StatisticsService statistics;
    @Autowired MockMvc api;

    @BeforeEach
    void reset() {
        db.execute("""
                UPDATE screening_seats SET status = 'AVAILABLE', reservation_id = NULL;
                DELETE FROM reservation_items;
                DELETE FROM booking_attempts;
                DELETE FROM reservations;
                """);
    }

    private ReservationResponse book(long user, Long... seats) {
        return booking.createReservation(new CreateReservationRequest(user, 1L, List.of(seats)));
    }

    @Test
    void paymentIsIdempotent() {
        var held = book(1, 32L, 31L);
        long id = held.reservationId();
        assertEquals(700, held.totalAmount().intValueExact());
        assertEquals(held, reservations.getById(id, 1));
        assertThrows(BookingException.class, () -> reservations.confirmPayment(id, 2));
        var paid = reservations.confirmPayment(id, 1);
        assertEquals("PAID", paid.status());
        assertEquals(paid, reservations.confirmPayment(id, 1));
        assertThrows(BookingException.class, () -> reservations.cancel(id, 1));
        assertEquals(2, count("SELECT count(*) FROM screening_seats WHERE status='SOLD'"));
        assertEquals(1, count("SELECT count(*) FROM booking_attempts WHERE result='SUCCESS'"));
    }

    @Test
    void booksSeatsWithGapsAndDifferentRows() throws Exception {
        api.perform(post("/api/reservations").contentType("application/json").content("""
                {"userId":1,"screeningId":1,"seatIds":[31,33,42]}
                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.seatIds").value(org.hamcrest.Matchers.containsInAnyOrder(31, 33, 42)))
                .andExpect(jsonPath("$.totalAmount").value(1050));

        assertThrows(BookingException.class, () -> book(2, 1L, 33L, 50L));
        assertBookings(1, 3);
    }

    @Test
    void rejectsDuplicatesWithoutHoldingSeats() throws Exception {
        api.perform(post("/api/reservations").contentType("application/json").content("""
                {"userId":1,"screeningId":1,"seatIds":[31,31]}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DUPLICATE_SEATS"));

        assertEquals(0, count("SELECT count(*) FROM reservations"));
        assertEquals(0, count("SELECT count(*) FROM reservation_items"));
        assertEquals(0, count("SELECT count(*) FROM screening_seats WHERE status <> 'AVAILABLE'"));
        assertEquals(1, statistics.getStatistics().failedAttempts());
    }

    @Test
    void catalogShowsSeparateSeatStates() throws Exception {
        book(1, 1L);
        api.perform(get("/api/users")).andExpect(status().isOk())
                .andExpect(jsonPath("$[2].username").exists());
        api.perform(get("/api/movies")).andExpect(status().isOk())
                .andExpect(jsonPath("$[1].title").exists());
        api.perform(get("/api/screenings?movieId=1")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].movieId").value(1));
        api.perform(get("/api/screenings/1/seats")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].seatId").value(1))
                .andExpect(jsonPath("$[0].status").value("HELD"));
        api.perform(get("/api/screenings/2/seats")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].seatId").value(1))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }

    @Test
    void databaseRejectsDuplicateSeatsAndWrongScreening() {
        long id = book(1, 31L).reservationId();
        assertThrows(DataIntegrityViolationException.class, () ->
                db.update("INSERT INTO seats(hall_id, row_number, seat_number) VALUES (1, 1, 1)"));
        assertThrows(DataIntegrityViolationException.class, () ->
                db.update("INSERT INTO reservation_items(reservation_id, seat_id, price) VALUES (?, 31, 350)", id));
        assertThrows(DataIntegrityViolationException.class, () ->
                db.update("UPDATE screening_seats SET status='HELD', reservation_id=? WHERE screening_id=2 AND seat_id=31", id));
    }

    @Test
    void cancellationReleasesOnlyOwnedSeats() {
        long id = book(1, 31L).reservationId();
        assertThrows(BookingException.class, () -> reservations.cancel(id, 2));
        assertThrows(BookingException.class, () -> book(2, 31L, 32L));
        book(2, 32L);
        assertEquals("CANCELLED", reservations.cancel(id, 1).status());
        book(2, 31L);
        assertEquals(1, count("SELECT count(*) FROM booking_attempts WHERE result='FAILED'"));
        assertEquals(3, count("SELECT count(*) FROM booking_attempts WHERE result='SUCCESS'"));
    }

    @Test
    void schedulerReleasesExpiredSeats() {
        long id = book(1, 31L).reservationId();
        db.update("UPDATE reservations SET expires_at = now()");
        assertThrows(BookingException.class, () -> reservations.confirmPayment(id, 1));
        scheduler.expireReservations();
        assertEquals("EXPIRED", reservations.getById(id, 1).status());
        book(2, 31L);
    }

    @Test
    void statisticsReflectAttemptsAndCurrentSeats() {
        book(1, 31L);
        assertThrows(BookingException.class, () -> book(2, 31L));

        var result = statistics.getStatistics();

        assertEquals(2, result.totalAttempts());
        assertEquals(1, result.successfulAttempts());
        assertEquals(1, result.failedAttempts());
        assertEquals(50.0, result.successRate());
        assertEquals(1L, result.failureReasons().get("SEAT_UNAVAILABLE"));
        assertEquals(1, result.heldSeats());
        assertEquals(0, result.soldSeats());
        assertEquals(0, result.expiredReservations());
    }

    @Test
    void emptyStatisticsHaveZeroSuccessRate() {
        var result = statistics.getStatistics();

        assertEquals(0, result.totalAttempts());
        assertEquals(0.0, result.successRate());
        assertTrue(result.failureReasons().isEmpty());
    }

    @Test
    void formatsHaveIndependentSeats() throws Exception {
        api.perform(get("/api/screenings?movieId=3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].format", org.hamcrest.Matchers.hasItems("2D", "3D", "IMAX", "Dolby Atmos")));

        long screening = db.queryForObject("SELECT id FROM screenings WHERE movie_id=3 AND format='IMAX'", Long.class);
        long seat = db.queryForObject("SELECT min(seat_id) FROM screening_seats WHERE screening_id=?", Long.class, screening);
        assertThrows(BookingException.class, () -> book(1, seat));
        booking.createReservation(new CreateReservationRequest(1L, screening, List.of(seat)));
        assertEquals(1, count("SELECT count(*) FROM screening_seats WHERE status='HELD'"));
    }

    @Test
    void expandedCatalogHasMoviesAndSeveralDates() {
        assertEquals(7, count("SELECT count(*) FROM movies"));
        assertEquals(20, count("SELECT count(*) FROM screenings"));
        assertEquals(1000, count("SELECT count(*) FROM screening_seats"));
    }

    @Test
    void competingPaymentsAndExpiration() throws Exception {
        long id = book(1, 31L).reservationId();
        db.update("UPDATE reservations SET expires_at = now()");
        race(() -> reservations.confirmPayment(id, 1), () -> reservations.expire(id));
        assertEquals("EXPIRED", reservations.getById(id, 1).status());
        assertEquals(50, count("SELECT count(*) FROM screening_seats WHERE screening_id = 1 AND reservation_id IS NULL"));
    }

    @Test
    void sameSeat() throws Exception {
        race(() -> book(1, 31L), () -> book(2, 31L));
        assertBookings(1, 1);
    }

    @Test
    void overlap() throws Exception {
        race(() -> book(1, 31L, 32L), () -> book(2, 33L, 32L));
        assertBookings(1, 2);
    }

    @Test
    void independentSeats() throws Exception {
        race(() -> book(1, 31L), () -> book(2, 32L));
        assertBookings(2, 2);
    }

    private int count(String sql) {
        return db.queryForObject(sql, Integer.class);
    }

    private void assertBookings(int bookings, int seats) {
        assertEquals(bookings, count("SELECT count(*) FROM booking_attempts WHERE result='SUCCESS'"));
        assertEquals(2 - bookings, count("SELECT count(*) FROM booking_attempts WHERE result='FAILED'"));
        assertEquals(bookings, count("SELECT count(*) FROM reservations"));
        assertEquals(seats, count("SELECT count(*) FROM reservation_items"));
        assertEquals(seats, count("SELECT count(*) FROM screening_seats WHERE status='HELD'"));
    }

    private void race(Runnable first, Runnable second) throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var tasks = new java.util.ArrayList<Future<Void>>();
            for (var action : List.of(first, second)) {
                tasks.add(pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        action.run();
                    } catch (BookingException error) {
                        assertTrue(List.of("SEAT_UNAVAILABLE", "RESERVATION_EXPIRED").contains(error.getCode()));
                    }
                    return null;
                }));
            }
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            for (var task : tasks) {
                task.get(10, TimeUnit.SECONDS);
            }
        }
    }
}
