package ru.cinema.booking.entity;

import jakarta.persistence.*;

@Entity @Table(name="movies")
public class Movie {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false) private String title;
    @Column(nullable=false) private Integer duration;
    protected Movie() {}
    public Long getId(){return id;} public String getTitle(){return title;} public Integer getDuration(){return duration;}
}
