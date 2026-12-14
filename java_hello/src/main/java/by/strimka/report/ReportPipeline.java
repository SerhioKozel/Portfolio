package by.strimka.report;

import by.strimka.domain.PeriodRecord;
import by.strimka.evaluation.QualityEntry;
import by.strimka.input.CsvInput;
import by.strimka.input.CsvReadError;
import by.strimka.input.CsvReadResult;
import by.strimka.validation.InputValidator;
import by.strimka.validation.ValidationResult;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.util.ArrayList;
import java.util.List;

/**
 * Общий конвейер расчёта отчёта: чтение CSV, проверка, расчёт и маппинг.
 * Используется CLI и REST, чтобы правила и ошибки ввода не расходились.
 */
public final class ReportPipeline {

    private static final String ENCODING_ERROR = "файл не в кодировке UTF-8";
    private static final String READ_ERROR = "файл не читается";

    private ReportPipeline() {
    }

    /**
     * Результат конвейера.
     */
    public sealed interface Result permits Result.Calculated, Result.Rejected {

        /**
         * Отчёт рассчитан (возможно частично), ошибки относятся к строкам.
         */
        record Calculated(QualityReport report, List<CsvReadError> errors,
                          List<String> excludedTeams, List<PeriodRecord> records) implements Result {

            /**
             * Копирует списки, чтобы результат не менялся извне.
             */
            public Calculated {
                errors = List.copyOf(errors);
                excludedTeams = List.copyOf(excludedTeams);
                records = List.copyOf(records);
            }
        }

        /**
         * Отчёт не создан: ошибка файла или нет оцениваемых команд.
         */
        record Rejected(List<CsvReadError> errors) implements Result {

            /**
             * Копирует список ошибок.
             */
            public Rejected {
                errors = List.copyOf(errors);
            }
        }
    }

    /**
     * Выполняет полный расчёт по CSV-потоку.
     */
    public static Result process(InputStream csv, ReportCalculator calculator) {
        CsvReadResult read;
        try {
            read = CsvInput.read(csv);
        } catch (CharacterCodingException exception) {
            return new Result.Rejected(List.of(new CsvReadError(0, null, ENCODING_ERROR)));
        } catch (IOException exception) {
            return new Result.Rejected(List.of(new CsvReadError(0, null, READ_ERROR)));
        }

        ValidationResult validation = InputValidator.validate(read);
        List<CsvReadError> errors = new ArrayList<>(validation.errors());
        // Файл из одного заголовка не содержит ошибок формата, но и расчёт по нему невозможен.
        if (read.rows().isEmpty() && errors.isEmpty()) {
            errors.add(new CsvReadError(0, null, "нет строк данных после заголовка"));
        }
        // Отчёта нет, если ошибка уровня файла или ни одна команда не может быть оценена.
        boolean fileLevelError = errors.stream().anyMatch(error -> error.line() == 0);
        if (fileLevelError || validation.records().isEmpty()) {
            return new Result.Rejected(List.copyOf(errors));
        }

        List<PeriodRecord> records = validation.records();
        List<QualityEntry> entries = calculator.calculate(records);
        QualityReport report = ReportMapper.toReport(entries);
        return new Result.Calculated(report, errors, validation.excludedTeams(), records);
    }
}
