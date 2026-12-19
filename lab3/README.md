# Cinema Booking

Учебное монолитное приложение для бронирования билетов в кинотеатре.

## Стек

- Java 21
- Spring Boot 3.5
- Spring Web и Thymeleaf
- Spring Data JPA для каталога
- JdbcClient и PostgreSQL `FOR UPDATE` для конкурентного бронирования
- Flyway
- PostgreSQL
- Maven

## Запуск

1. Запустите базу данных:

   ```bash
   docker compose up -d
   ```

2. Запустите приложение:

   ```bash
   mvn spring-boot:run
   ```

3. Откройте [http://localhost:8080/](http://localhost:8080/).

Flyway автоматически создаёт схему, тестовых пользователей, два фильма, зал на 50 мест и два сеанса.

## Проверка тестами

```bash
mvn test
```

Интеграционные тесты используют PostgreSQL Embedded и применяют реальные Flyway-миграции. Они проверяют атомарное бронирование, конкурентные запросы, оплату, отмену, истечение срока и статистику.

## Демонстрационный сценарий

1. Откройте приложение в двух вкладках.
2. Выберите разных тестовых пользователей и один сеанс.
3. Выберите одни и те же места в обеих вкладках.
4. В одной вкладке бронь создастся, во второй будет `409 Conflict`.
5. Подтвердите оплату в первой вкладке.
6. Для демонстрации истечения срока временно задайте короткий `booking.hold-duration` в `application.yml`, создайте бронь и дождитесь освобождения мест.
7. Обновите статистику и покажите успешные/неуспешные попытки.

## Основные API

- `GET /api/users`
- `GET /api/movies`
- `GET /api/screenings?movieId=1`
- `GET /api/screenings/{id}/seats`
- `POST /api/reservations`
- `GET /api/reservations/{id}`
- `POST /api/reservations/{id}/confirm-payment`
- `POST /api/reservations/{id}/cancel`
- `GET /api/statistics`

Для операций с существующей бронью передавайте `X-User-Id`.
