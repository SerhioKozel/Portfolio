package by.strimka.web.dto;

import by.strimka.storage.ApiTokenRecord;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Ответ на выпуск API-токена. Исходное значение показывается один раз и не хранится.
 */
@JsonPropertyOrder({"id", "name", "token", "prefix", "expiresAt"})
@Schema(description = "Выпущенный API-токен")
public record ApiTokenCreatedResponse(
        @Schema(description = "Идентификатор токена") long id,
        @Schema(description = "Имя токена") String name,
        @Schema(description = "Исходное значение токена, показывается один раз") String token,
        @Schema(description = "Префикс токена") String prefix,
        @Schema(description = "Момент истечения срока") Instant expiresAt) {

    /**
     * Собирает ответ из сохранённой записи и исходного значения токена.
     */
    public static ApiTokenCreatedResponse from(ApiTokenRecord record, String token) {
        return new ApiTokenCreatedResponse(record.id(), record.name(), token,
                record.tokenPrefix(), record.expiresAt());
    }
}
