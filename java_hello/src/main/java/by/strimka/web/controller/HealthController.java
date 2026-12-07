package by.strimka.web.controller;

import by.strimka.web.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Служебный эндпоинт проверки доступности сервиса.
 */
@RestController
@RequestMapping("/api/v1/health")
@Tag(name = "Служебные", description = "Проверка доступности сервиса")
public class HealthController {

    private final String applicationName;

    /**
     * Создаёт контроллер с именем приложения из конфигурации.
     */
    public HealthController(@Value("${spring.application.name:metrics-calculator}") String applicationName) {
        this.applicationName = applicationName;
    }

    /**
     * Возвращает признак доступности сервиса.
     */
    @GetMapping
    @Operation(summary = "Проверить доступность сервиса",
            description = "Возвращает статус UP и имя приложения.")
    @ApiResponse(responseCode = "200", description = "Сервис доступен",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = HealthResponse.class)))
    public HealthResponse health() {
        return new HealthResponse("UP", applicationName);
    }
}
