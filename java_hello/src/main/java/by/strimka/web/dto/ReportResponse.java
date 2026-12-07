package by.strimka.web.dto;

import by.strimka.report.QualityReport;
import by.strimka.web.service.Calculation;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Ответ REST: отчёт, ошибки входа и исключённые команды.
 */
@JsonPropertyOrder({"report", "errors", "excludedTeams"})
@Schema(description = "Результат расчёта: отчёт и сведения о качестве входа")
public record ReportResponse(
        @JsonProperty("report")
        @Schema(description = "Отчёт по оценённым командам") QualityReport report,
        @JsonProperty("errors")
        @Schema(description = "Ошибки строк или файла") List<InputErrorDto> errors,
        @JsonProperty("excludedTeams")
        @Schema(description = "Команды, исключённые из оценки") List<String> excludedTeams) {

    /**
     * Копирует списки, чтобы ответ не менялся извне.
     */
    public ReportResponse {
        errors = List.copyOf(errors);
        excludedTeams = List.copyOf(excludedTeams);
    }

    /**
     * Собирает ответ из результата расчёта.
     */
    public static ReportResponse from(Calculation calculation) {
        List<InputErrorDto> errors = calculation.errors().stream().map(InputErrorDto::from).toList();
        return new ReportResponse(calculation.report(), errors, calculation.excludedTeams());
    }
}
