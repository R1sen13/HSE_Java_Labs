ALTER TABLE screenings ADD COLUMN format VARCHAR(20) NOT NULL DEFAULT '2D';

INSERT INTO halls (name) VALUES ('Зал 2'), ('Зал 3'), ('Зал 4');

INSERT INTO seats (hall_id, row_number, seat_number)
SELECT h.id, r, s
FROM (VALUES ('Зал 2', 6), ('Зал 3', 4), ('Зал 4', 5)) AS layout(name, rows_count)
JOIN halls h ON h.name = layout.name
CROSS JOIN generate_series(1, layout.rows_count) r
CROSS JOIN generate_series(1, 10) s;

INSERT INTO screenings (movie_id, hall_id, format, start_time)
SELECT m.id, h.id, program.format, CURRENT_DATE + program.starts
FROM (VALUES
    ('Назад в будущее', 'Зал 2', 'IMAX', INTERVAL '1 day 16 hours'),
    ('Дюна', 'Зал 2', 'IMAX', INTERVAL '1 day 19 hours'),
    ('Дюна', 'Зал 3', '3D', INTERVAL '1 day 17 hours'),
    ('Гарри Поттер и философский камень', 'Зал 3', '3D', INTERVAL '2 days 14 hours'),
    ('Унесённые призраками', 'Зал 4', 'Dolby Atmos', INTERVAL '1 day 15 hours'),
    ('Дюна', 'Зал 4', 'Dolby Atmos', INTERVAL '1 day 20 hours'),
    ('Брат', 'Зал 4', 'Dolby Atmos', INTERVAL '2 days 19 hours'),
    ('Побег из Шоушенка', 'Зал 4', 'Dolby Atmos', INTERVAL '3 days 18 hours'),
    ('1+1', 'Зал 4', 'Dolby Atmos', INTERVAL '4 days 19 hours')
) AS program(title, hall, format, starts)
JOIN movies m ON m.title = program.title
JOIN halls h ON h.name = program.hall;

INSERT INTO screening_seats (screening_id, seat_id, hall_id, status, price)
SELECT sc.id, s.id, s.hall_id, 'AVAILABLE',
       CASE WHEN s.row_number <= 2 THEN 450 ELSE 350 END
FROM screenings sc
JOIN seats s ON s.hall_id = sc.hall_id
WHERE sc.format <> '2D';
