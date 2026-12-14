package by.strimka.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Точка входа REST-сервиса. Сканируются пакеты {@code web} и {@code storage}:
 * CLI, домен и утилиты остаются вне Spring-контейнера.
 */
@SpringBootApplication(scanBasePackages = {"by.strimka.web", "by.strimka.storage"})
@OpenAPIDefinition(info = @Info(
        title = "Калькулятор метрик качества и DORA",
        version = "1.0.0",
        description = "Расчёт отчёта по CSV: метрики качества и DORA, ошибки входа и исключённые команды."))
public class WebApplication {

    /**
     * Запускает встроенный веб-сервер.
     */
    public static void main(String[] args) {
        SpringApplication.run(WebApplication.class, args);
    }
}
