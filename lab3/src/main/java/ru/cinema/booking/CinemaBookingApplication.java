package ru.cinema.booking;

import java.util.Map;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class CinemaBookingApplication {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(CinemaBookingApplication.class);
        app.setBannerMode(Banner.Mode.OFF);
        app.setDefaultProperties(Map.of("logging.level.root", "WARN"));

        System.out.println("Запускаем кинотеатр…");
        var env = app.run(args).getEnvironment();
        String url = "http://localhost:" + env.getRequiredProperty("local.server.port")
                + env.getProperty("server.servlet.context-path", "") + "/";
        System.out.printf("""

                Кинотеатр готов к работе
                Откройте %s в браузере, чтобы перейти на сайт.

                Для остановки нажмите Ctrl+C.
                %n""", url);
    }
}
