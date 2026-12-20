package ru.cinema.booking.service;

import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ru.cinema.booking.dto.CreateReservationRequest;
import ru.cinema.booking.dto.ReservationResponse;
import ru.cinema.booking.exception.BookingException;
import ru.cinema.booking.repository.BookingRepository;

@Service
public class BookingService {
    private final BookingValidator validator;
    private final BookingRepository repository;
    private final BookingAttemptService attempts;
    private final TransactionTemplate transaction;
    private final Duration holdDuration;

    public BookingService(BookingValidator validator, BookingRepository repository,
                          BookingAttemptService attempts, TransactionTemplate transaction,
                          @Value("${booking.hold-duration:5m}") Duration holdDuration) {
        this.validator = validator;
        this.repository = repository;
        this.attempts = attempts;
        this.transaction = transaction;
        this.holdDuration = holdDuration;
    }

    public ReservationResponse createReservation(CreateReservationRequest request) {
        try {
            validator.validateRequest(request);
            return transaction.execute(status -> reserve(request));
        } catch (BookingException error) {
            Long user = request == null ? null : request.userId();
            Long screening = request == null ? null : request.screeningId();
            attempts.recordFailure(user, screening, error.getCode());
            throw error;
        }
    }

    private ReservationResponse reserve(CreateReservationRequest request) {
        repository.checkUserAndScreening(request.userId(), request.screeningId());
        var seats = repository.lockSeats(request.screeningId(), request.seatIds());
        validator.validateSeats(seats, request.seatIds().size());

        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        Instant expiresAt = now.plus(holdDuration);
        long id = repository.create(request.userId(), request.screeningId(), now, expiresAt);
        for (var seat : seats) {
            repository.hold(id, request.screeningId(), seat);
        }
        attempts.recordSuccess(request.userId(), request.screeningId());
        return ReservationService.response(id, "HELD", expiresAt, repository.items(id));
    }
}
