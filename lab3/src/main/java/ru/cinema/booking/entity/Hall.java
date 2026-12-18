package ru.cinema.booking.entity;

import jakarta.persistence.*;

@Entity @Table(name="halls")
public class Hall {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, unique=true) private String name;
    protected Hall() {}
    public Long getId(){return id;} public String getName(){return name;}
}
