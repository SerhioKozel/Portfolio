package by.strimka.web.dto;

import by.strimka.storage.ApiTokenRecord;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * API-токен в списке. Исходное значение и хеш не возвращаются.
 */
@JsonPropertyOrder({"id", "name", "prefix", "createdAt", "lastUsedAt", "expiresAt", "revokedAt"})
@Schema(description = "Метаданные API-токена")
public record ApiTokenResponse(
        @Schema(description = "Идентификатор токена") long id,
        @Schema(description = "Имя токена") String name,
        @Schema(description = "Префикс токена") String prefix,
        @Schema(description = "Момент выпуска") Instant createdAt,
        @Schema(description = "Момент последнего использования") Instant lastUsedAt,
        @Schema(description = "Момент истечения срока") Instant expiresAt,
        @Schema(description = "Момент отзыва") Instant revokedAt) {

    /**
     * Преобразует запись хранилища в ответ API без хеша.
     */
    public static ApiTokenResponse from(ApiTokenRecord record) {
        return new ApiTokenResponse(record.id(), record.name(), record.tokenPrefix(),
                record.createdAt(), record.lastUsedAt(), record.expiresAt(), record.revokedAt());
    }
}
