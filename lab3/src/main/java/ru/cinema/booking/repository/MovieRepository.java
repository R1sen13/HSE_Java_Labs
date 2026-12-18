package ru.cinema.booking.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.cinema.booking.entity.Movie;
public interface MovieRepository extends JpaRepository<Movie, Long> {}
