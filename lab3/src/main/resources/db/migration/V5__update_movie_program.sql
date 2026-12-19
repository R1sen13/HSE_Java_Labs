UPDATE movies SET title = 'Назад в будущее', duration = 116 WHERE title = 'Интерстеллар';
UPDATE movies SET title = 'Унесённые призраками', duration = 124 WHERE title = 'Начало';
UPDATE movies SET title = 'Дюна', duration = 155 WHERE title = 'Дюна: Часть вторая';
UPDATE movies SET title = 'Побег из Шоушенка', duration = 142 WHERE title = 'Оппенгеймер';
UPDATE movies SET title = '1+1', duration = 112 WHERE title = 'Паразиты';
UPDATE movies SET title = 'Брат', duration = 95 WHERE title = 'Грань будущего';

INSERT INTO movies (title, duration) VALUES ('Гарри Поттер и философский камень', 152);

INSERT INTO screenings (movie_id, hall_id, start_time)
SELECT id, 1, CURRENT_DATE + INTERVAL '7 days 18 hours'
FROM movies WHERE title = 'Гарри Поттер и философский камень';

INSERT INTO screening_seats (screening_id, seat_id, hall_id, status, price)
SELECT sc.id, s.id, s.hall_id, 'AVAILABLE',
       CASE WHEN s.row_number <= 2 THEN 450 ELSE 350 END
FROM screenings sc
JOIN movies m ON m.id = sc.movie_id
JOIN seats s ON s.hall_id = sc.hall_id
WHERE m.title = 'Гарри Поттер и философский камень';
