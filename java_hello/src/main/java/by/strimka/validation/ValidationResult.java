package by.strimka.validation;

import by.strimka.domain.PeriodRecord;
import by.strimka.input.CsvReadError;
import java.util.List;

/**
 * Результат проверки: записи команд, которые можно оценить, все ошибки и команды, исключённые из оценки.
 * Команда исключается целиком, если хотя бы одна её строка содержит ошибку.
 */
public record ValidationResult(List<PeriodRecord> records, List<CsvReadError> errors, List<String> excludedTeams) {

    /**
     * Компактный конструктор: копии списков защищают результат от изменения извне.
     */
    public ValidationResult {
        records = List.copyOf(records);
        errors = List.copyOf(errors);
        excludedTeams = List.copyOf(excludedTeams);
    }

    public boolean isValid() {
        return errors.isEmpty();
    }
}
