INSERT INTO users (id, username, email) VALUES
(1, 'alice', 'alice@example.com'),
(2, 'bob', 'bob@example.com'),
(3, 'charlie', 'charlie@example.com');

INSERT INTO movies (id, title, duration) VALUES
(1, 'Интерстеллар', 169),
(2, 'Начало', 148);

INSERT INTO halls (id, name) VALUES (1, 'Зал 1');

INSERT INTO seats (hall_id, row_number, seat_number)
SELECT 1, r, s
FROM generate_series(1, 5) AS r
CROSS JOIN generate_series(1, 10) AS s;

INSERT INTO screenings (id, movie_id, hall_id, start_time) VALUES
(1, 1, 1, CURRENT_TIMESTAMP + INTERVAL '1 day'),
(2, 2, 1, CURRENT_TIMESTAMP + INTERVAL '2 days');

INSERT INTO screening_seats (screening_id, seat_id, hall_id, status, price)
SELECT sc.id, se.id, sc.hall_id, 'AVAILABLE',
       CASE WHEN se.row_number <= 2 THEN 450.00 ELSE 350.00 END
FROM screenings sc
JOIN seats se ON se.hall_id = sc.hall_id;

SELECT setval(pg_get_serial_sequence('users', 'id'), (SELECT MAX(id) FROM users));
SELECT setval(pg_get_serial_sequence('movies', 'id'), (SELECT MAX(id) FROM movies));
SELECT setval(pg_get_serial_sequence('halls', 'id'), (SELECT MAX(id) FROM halls));
SELECT setval(pg_get_serial_sequence('screenings', 'id'), (SELECT MAX(id) FROM screenings));
SELECT setval(pg_get_serial_sequence('seats', 'id'), (SELECT MAX(id) FROM seats));
