package ru.cinema.booking.controller;

import java.util.List;
import org.springframework.web.bind.annotation.*;
import ru.cinema.booking.dto.*;
import ru.cinema.booking.service.CatalogService;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService service;
    public CatalogController(CatalogService service) { this.service = service; }

    @GetMapping("/users")
    public List<UserResponse> getUsers() { return service.getUsers(); }

    @GetMapping("/movies")
    public List<MovieResponse> getMovies() { return service.getMovies(); }

    @GetMapping("/screenings")
    public List<ScreeningResponse> getScreenings(@RequestParam(required=false) Long movieId) {
        return service.getScreenings(movieId);
    }

    @GetMapping("/screenings/{id}/seats")
    public List<SeatResponse> getSeats(@PathVariable long id) { return service.getSeats(id); }
}
