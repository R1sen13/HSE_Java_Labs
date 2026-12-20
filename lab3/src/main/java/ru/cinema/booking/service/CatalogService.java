package ru.cinema.booking.service;

import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import ru.cinema.booking.dto.*;
import ru.cinema.booking.entity.Screening;
import ru.cinema.booking.exception.BookingException;
import ru.cinema.booking.repository.*;

@Service
public class CatalogService {
    private final UserRepository users;
    private final MovieRepository movies;
    private final ScreeningRepository screenings;
    private final CatalogSeatRepository seats;

    public CatalogService(UserRepository users, MovieRepository movies,
                          ScreeningRepository screenings, CatalogSeatRepository seats) {
        this.users = users;
        this.movies = movies;
        this.screenings = screenings;
        this.seats = seats;
    }

    public List<UserResponse> getUsers() {
        return users.findAll().stream()
                .map(u -> new UserResponse(u.getId(), u.getUsername(), u.getEmail())).toList();
    }

    public List<MovieResponse> getMovies() {
        return movies.findAll().stream()
                .map(m -> new MovieResponse(m.getId(), m.getTitle(), m.getDuration())).toList();
    }

    public List<ScreeningResponse> getScreenings(Long movieId) {
        List<Screening> found = movieId == null
                ? screenings.findAll().stream().sorted(Comparator.comparing(Screening::getStartTime)).toList()
                : screenings.findAllByMovieIdOrderByStartTimeAsc(movieId);
        return found.stream().map(s -> new ScreeningResponse(
                s.getId(), s.getMovieId(), s.getHallId(), s.getStartTime(), s.getFormat())).toList();
    }

    public List<SeatResponse> getSeats(long screeningId) {
        if (!seats.screeningExists(screeningId)) {
            throw new BookingException("NOT_FOUND", "Сеанс не найден");
        }
        return seats.findByScreeningId(screeningId).stream()
                .map(s -> new SeatResponse(s.seatId(), s.rowNumber(), s.seatNumber(), s.status(), s.price()))
                .toList();
    }
}
