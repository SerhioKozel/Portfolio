package by.strimka.web.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Запрос создания или изменения команды.
 */
@JsonPropertyOrder({"name", "purpose", "criticality"})
@Schema(description = "Данные команды")
public record TeamRequest(
        @Schema(description = "Название команды", example = "Payments") String name,
        @Schema(description = "Назначение команды", example = "Платежи") String purpose,
        @Schema(description = "Критичность в формате CSV",
                example = "BestEfforts") String criticality) {
}
