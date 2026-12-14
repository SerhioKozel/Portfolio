package by.strimka.web.dto;

import by.strimka.storage.MetricPeriodRecord;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/**
 * Период команды в ответе REST API.
 */
@JsonPropertyOrder({"id", "teamId", "year", "month", "prodBugs", "closedTasks", "testBugs",
        "testingTime", "leadTime", "changesLeadTime", "releases", "failures", "mttr",
        "createdAt", "updatedAt"})
@Schema(description = "Сохранённые метрики команды за месяц")
public record PeriodResponse(
        @Schema(description = "Идентификатор периода") long id,
        @Schema(description = "Идентификатор команды") long teamId,
        @Schema(description = "Год периода") int year,
        @Schema(description = "Месяц периода") int month,
        @Schema(description = "Баги в продакшене") int prodBugs,
        @Schema(description = "Закрытые задачи") int closedTasks,
        @Schema(description = "Баги, найденные тестированием") int testBugs,
        @Schema(description = "Время тестирования") double testingTime,
        @Schema(description = "Время выполнения задачи") double leadTime,
        @Schema(description = "Время доставки изменения") double changesLeadTime,
        @Schema(description = "Количество релизов") int releases,
        @Schema(description = "Количество сбоев") int failures,
        @Schema(description = "Среднее время восстановления") double mttr,
        @Schema(description = "Момент создания") Instant createdAt,
        @Schema(description = "Момент последнего изменения") Instant updatedAt) {

    /**
     * Преобразует запись хранилища в ответ API.
     */
    public static PeriodResponse from(MetricPeriodRecord record) {
        return new PeriodResponse(record.id(), record.teamId(), record.year(), record.month(),
                record.prodBugs(), record.closedTasks(), record.testBugs(), record.testingTime(),
                record.leadTime(), record.changesLeadTime(), record.releases(), record.failures(),
                record.mttr(), record.createdAt(), record.updatedAt());
    }
}
