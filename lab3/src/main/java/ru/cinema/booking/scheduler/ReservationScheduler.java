package ru.cinema.booking.scheduler;

import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.cinema.booking.repository.BookingRepository;
import ru.cinema.booking.service.ReservationService;

@Component
@EnableScheduling
public class ReservationScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReservationScheduler.class);
    private final BookingRepository repository;
    private final ReservationService service;

    public ReservationScheduler(BookingRepository repository, ReservationService service) {
        this.repository = repository;
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${booking.expiration-check-ms:5000}")
    public void expireReservations() {
        for (long id : repository.expiredIds(Instant.now())) {
            try {
                service.expire(id);
            } catch (RuntimeException error) {
                log.error("Не удалось освободить бронь {}", id, error);
            }
        }
    }
}
