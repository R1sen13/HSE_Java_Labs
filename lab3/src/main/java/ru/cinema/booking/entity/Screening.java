package ru.cinema.booking.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity @Table(name="screenings")
public class Screening {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="movie_id", nullable=false) private Long movieId;
    @Column(name="hall_id", nullable=false) private Long hallId;
    @Column(name="start_time", nullable=false) private Instant startTime;
    @Column(nullable = false) private String format;

    public String getFormat() { return format; }

    protected Screening() {}
    public Long getId(){return id;} public Long getMovieId(){return movieId;} public Long getHallId(){return hallId;} public Instant getStartTime(){return startTime;}
}
