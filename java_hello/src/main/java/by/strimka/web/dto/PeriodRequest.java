package by.strimka.web.dto;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

/**
 * Запрос создания периода команды. Числа передаются точно, чтобы отличить
 * целые счётчики от дробных значений и не потерять точность.
 */
@JsonPropertyOrder({"year", "month", "prodBugs", "closedTasks", "testBugs", "testingTime",
        "leadTime", "changesLeadTime", "releases", "failures", "mttr"})
@Schema(description = "Метрики команды за новый месяц")
public record PeriodRequest(
        @Schema(description = "Год периода", example = "2026") BigDecimal year,
        @Schema(description = "Месяц периода", example = "9") BigDecimal month,
        @Schema(description = "Баги в продакшене") BigDecimal prodBugs,
        @Schema(description = "Закрытые задачи") BigDecimal closedTasks,
        @Schema(description = "Баги, найденные тестированием") BigDecimal testBugs,
        @Schema(description = "Время тестирования") BigDecimal testingTime,
        @Schema(description = "Время выполнения задачи") BigDecimal leadTime,
        @Schema(description = "Время доставки изменения") BigDecimal changesLeadTime,
        @Schema(description = "Количество релизов") BigDecimal releases,
        @Schema(description = "Количество сбоев") BigDecimal failures,
        @Schema(description = "Среднее время восстановления") BigDecimal mttr) {
}
