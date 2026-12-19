package ru.cinema.booking.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class ScreeningSeatId implements Serializable {
    private Long screeningId;
    private Long seatId;

    public Long getScreeningId() { return screeningId; }

    public Long getSeatId() { return seatId; }

    @Override
    public boolean equals(Object other) {
        return other instanceof ScreeningSeatId id
                && Objects.equals(screeningId, id.screeningId)
                && Objects.equals(seatId, id.seatId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(screeningId, seatId);
    }
}
