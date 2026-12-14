package by.strimka.web.service;

import by.strimka.domain.PeriodRecord;
import by.strimka.input.CsvReadError;
import by.strimka.report.QualityReport;
import java.util.List;

/**
 * Результат расчёта для REST и веб-интерфейса: отчёт, сведения об ошибках входа
 * и принятые записи для сохранения в PostgreSQL.
 */
public record Calculation(QualityReport report, List<CsvReadError> errors, List<String> excludedTeams,
                          List<PeriodRecord> records) {

    /**
     * Копирует списки, чтобы результат не менялся извне.
     */
    public Calculation {
        errors = List.copyOf(errors);
        excludedTeams = List.copyOf(excludedTeams);
        records = List.copyOf(records);
    }
}
