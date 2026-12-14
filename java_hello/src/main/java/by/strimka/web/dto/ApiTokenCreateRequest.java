package by.strimka.web.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Запрос выпуска API-токена. Срок жизни необязателен: по умолчанию 90 дней.
 */
@JsonPropertyOrder({"name", "ttlDays"})
@Schema(description = "Параметры нового API-токена")
public record ApiTokenCreateRequest(
        @Schema(description = "Имя токена, уникальное у пользователя", example = "CI pipeline")
        String name,
        @Schema(description = "Срок жизни в днях от 1 до 365", example = "90") Integer ttlDays) {
}
