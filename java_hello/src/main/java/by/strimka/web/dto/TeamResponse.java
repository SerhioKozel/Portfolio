package by.strimka.web.dto;

import by.strimka.storage.TeamRecord;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Команда в ответе REST API.
 */
@JsonPropertyOrder({"id", "name", "purpose", "criticality", "createdAt", "updatedAt"})
@Schema(description = "Сохранённая команда")
public record TeamResponse(
        @Schema(description = "Идентификатор команды") long id,
        @Schema(description = "Название команды") String name,
        @Schema(description = "Назначение команды") String purpose,
        @Schema(description = "Критичность в формате CSV") String criticality,
        @Schema(description = "Момент создания") Instant createdAt,
        @Schema(description = "Момент последнего изменения") Instant updatedAt) {

    /**
     * Преобразует запись хранилища в ответ API.
     */
    public static TeamResponse from(TeamRecord record) {
        return new TeamResponse(record.id(), record.name(), record.purpose(),
                record.criticality().csvValue(), record.createdAt(), record.updatedAt());
    }
}
