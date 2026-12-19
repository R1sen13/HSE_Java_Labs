INSERT INTO movies (title, duration)
SELECT 'Дюна: Часть вторая', 166
WHERE NOT EXISTS (SELECT 1 FROM movies WHERE title = 'Дюна: Часть вторая');

INSERT INTO movies (title, duration)
SELECT 'Оппенгеймер', 180
WHERE NOT EXISTS (SELECT 1 FROM movies WHERE title = 'Оппенгеймер');

INSERT INTO movies (title, duration)
SELECT 'Паразиты', 132
WHERE NOT EXISTS (SELECT 1 FROM movies WHERE title = 'Паразиты');

INSERT INTO movies (title, duration)
SELECT 'Грань будущего', 113
WHERE NOT EXISTS (SELECT 1 FROM movies WHERE title = 'Грань будущего');

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '3 days 18 hours 30 minutes'
FROM movies m
WHERE m.title = 'Интерстеллар'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '3 days 18 hours 30 minutes'
  );

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '5 days 15 hours'
FROM movies m
WHERE m.title = 'Интерстеллар'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '5 days 15 hours'
  );

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '4 days 20 hours 30 minutes'
FROM movies m
WHERE m.title = 'Начало'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '4 days 20 hours 30 minutes'
  );

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '1 day 19 hours'
FROM movies m
WHERE m.title = 'Дюна: Часть вторая'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '1 day 19 hours'
  );

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '3 days 16 hours'
FROM movies m
WHERE m.title = 'Дюна: Часть вторая'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '3 days 16 hours'
  );

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '2 days 20 hours'
FROM movies m
WHERE m.title = 'Оппенгеймер'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '2 days 20 hours'
  );

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '4 days 17 hours 30 minutes'
FROM movies m
WHERE m.title = 'Паразиты'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '4 days 17 hours 30 minutes'
  );

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT m.id, 1, CURRENT_DATE + INTERVAL '6 days 19 hours 30 minutes'
FROM movies m
WHERE m.title = 'Грань будущего'
  AND NOT EXISTS (
      SELECT 1 FROM screenings s
      WHERE s.movie_id = m.id
        AND s.start_time = CURRENT_DATE + INTERVAL '6 days 19 hours 30 minutes'
  );

INSERT INTO screening_seats (screening_id, seat_id, hall_id, status, price)
SELECT screening.id,
       seat.id,
       screening.hall_id,
       'AVAILABLE',
       CASE WHEN seat.row_number <= 2 THEN 450.00 ELSE 350.00 END
FROM screenings screening
JOIN seats seat ON seat.hall_id = screening.hall_id
WHERE NOT EXISTS (
    SELECT 1
    FROM screening_seats existing
    WHERE existing.screening_id = screening.id
      AND existing.seat_id = seat.id
);
