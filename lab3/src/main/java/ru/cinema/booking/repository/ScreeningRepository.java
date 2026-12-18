package ru.cinema.booking.repository;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.cinema.booking.entity.Screening;
public interface ScreeningRepository extends JpaRepository<Screening, Long> {
    List<Screening> findAllByMovieIdOrderByStartTimeAsc(Long movieId);
}
