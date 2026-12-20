package ru.cinema.booking.entity;

import jakarta.persistence.*;

@Entity @Table(name="users")
public class User {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false, length=100) private String username;
    @Column(nullable=false, unique=true) private String email;
    protected User() {}
    public Long getId(){return id;} public String getUsername(){return username;} public String getEmail(){return email;}
}
