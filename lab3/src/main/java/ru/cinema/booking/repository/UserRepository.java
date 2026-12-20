package ru.cinema.booking.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.cinema.booking.entity.User;
public interface UserRepository extends JpaRepository<User, Long> {}
