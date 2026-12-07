package by.strimka.web.service;

import by.strimka.input.CsvReadError;
import by.strimka.report.QualityReport;
import java.util.List;

/**
 * Результат расчёта для REST: отчёт и сведения об ошибках входа.
 */
public record Calculation(QualityReport report, List<CsvReadError> errors, List<String> excludedTeams) {

    /**
     * Копирует списки, чтобы результат не менялся извне.
     */
    public Calculation {
        errors = List.copyOf(errors);
        excludedTeams = List.copyOf(excludedTeams);
    }
}
