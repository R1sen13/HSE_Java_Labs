package ru.cinema.booking;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;
import ru.cinema.booking.dto.CreateReservationRequest;
import ru.cinema.booking.dto.ReservationResponse;
import ru.cinema.booking.exception.BookingException;
import ru.cinema.booking.repository.BookingRepository;
import ru.cinema.booking.repository.StatisticsRepository;
import ru.cinema.booking.scheduler.ReservationScheduler;
import ru.cinema.booking.service.*;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Timeout(30)
class BookingIntegrationTest {
    @EnableTransactionManagement
    static class Transactions {}

    private EmbeddedPostgres postgres;
    private AnnotationConfigApplicationContext context;
    private JdbcTemplate db;
    private BookingService booking;
    private ReservationService reservations;
    private ReservationScheduler scheduler;
    private StatisticsService statistics;

    @BeforeAll
    void start() throws Exception {
        postgres = EmbeddedPostgres.start();
        var source = postgres.getPostgresDatabase();
        db = new JdbcTemplate(source);
        Flyway.configure()
                .dataSource(source)
                .locations("classpath:db/migration")
                .load()
                .migrate();
        var manager = new DataSourceTransactionManager(source);
        var repository = new BookingRepository(JdbcClient.create(source));
        statistics = new StatisticsService(new StatisticsRepository(JdbcClient.create(source)));
        context = new AnnotationConfigApplicationContext();
        context.register(Transactions.class, ReservationService.class);
        context.registerBean(DataSourceTransactionManager.class, () -> manager);
        context.registerBean(BookingRepository.class, () -> repository);
        context.refresh();
        reservations = context.getBean(ReservationService.class);
        scheduler = new ReservationScheduler(repository, reservations);
        var attempts = new BookingAttemptServiceImpl(JdbcClient.create(source));
        booking = new BookingService(new BookingValidator(), repository, attempts,
                new TransactionTemplate(manager), Duration.ofMinutes(5));
    }

    @AfterAll
    void close() throws Exception {
        if (context != null) context.close();
        if (postgres != null) postgres.close();
    }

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
    void allowsSeatsWithGapsAndDifferentRows() {
        var held = book(1, 31L, 33L, 42L);

        assertEquals(3, held.seatIds().size());
        assertEquals(1050, held.totalAmount().intValueExact());
        assertEquals(3, count("SELECT count(*) FROM screening_seats WHERE status='HELD'"));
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
    void expandedCatalogHasMoviesAndSeveralDates() {
        assertEquals(6, count("SELECT count(*) FROM movies"));
        assertEquals(10, count("SELECT count(*) FROM screenings"));
        assertEquals(500, count("SELECT count(*) FROM screening_seats"));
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
