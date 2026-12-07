package by.strimka.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Ответ проверки доступности сервиса.
 */
@JsonPropertyOrder({"status", "application"})
@Schema(description = "Состояние сервиса")
public record HealthResponse(
        @JsonProperty("status")
        @Schema(description = "Статус сервиса, UP — доступен", example = "UP") String status,
        @JsonProperty("application")
        @Schema(description = "Имя приложения", example = "metrics-calculator") String application) {
}
