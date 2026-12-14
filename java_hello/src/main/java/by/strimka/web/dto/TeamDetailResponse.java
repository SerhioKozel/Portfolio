package by.strimka.web.dto;

import by.strimka.storage.MetricPeriodRecord;
import by.strimka.storage.TeamRecord;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

/**
 * Команда с сохранёнными периодами в ответе REST API.
 */
@JsonPropertyOrder({"id", "name", "purpose", "criticality", "createdAt", "updatedAt", "periods"})
@Schema(description = "Команда и её периоды")
public record TeamDetailResponse(
        @Schema(description = "Идентификатор команды") long id,
        @Schema(description = "Название команды") String name,
        @Schema(description = "Назначение команды") String purpose,
        @Schema(description = "Критичность в формате CSV") String criticality,
        @Schema(description = "Момент создания") Instant createdAt,
        @Schema(description = "Момент последнего изменения") Instant updatedAt,
        @Schema(description = "Периоды команды в порядке месяцев") List<PeriodResponse> periods) {

    /**
     * Копирует список периодов, чтобы ответ не менялся извне.
     */
    public TeamDetailResponse {
        periods = List.copyOf(periods);
    }

    /**
     * Преобразует команду и её периоды в ответ API.
     */
    public static TeamDetailResponse from(TeamRecord team, List<MetricPeriodRecord> periods) {
        return new TeamDetailResponse(team.id(), team.name(), team.purpose(),
                team.criticality().csvValue(), team.createdAt(), team.updatedAt(),
                periods.stream().map(PeriodResponse::from).toList());
    }
}
