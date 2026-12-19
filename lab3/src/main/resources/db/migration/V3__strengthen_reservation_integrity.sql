ALTER TABLE reservations
    ADD CONSTRAINT uq_reservation_id_screening UNIQUE (id, screening_id);

ALTER TABLE screening_seats
    ADD CONSTRAINT fk_screening_seat_reservation_screening
        FOREIGN KEY (reservation_id, screening_id)
        REFERENCES reservations(id, screening_id);
