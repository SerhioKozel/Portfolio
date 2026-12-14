package by.strimka.web.service;

import static by.strimka.helpers.CsvFixtures.HEADER;
import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.evaluation.TeamEvaluator;
import by.strimka.report.ReportCalculator;
import by.strimka.web.exception.InvalidCsvDataException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class ReportServiceTest {

    // Строка с запятой в числе: ошибка строки, команда Broken исключается.
    private static final String BROKEN_ROW = "9;2026;Broken;Тест;BestEfforts;5;100;30;200,5;1000;50;40;1;30";

    @Test
    @DisplayName("Корректный CSV даёт полный отчёт без ошибок")
    void calculate_returnsFullReport() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Calculation result = calculate(csv(VALID_ROW));
            assertEquals("Payments", result.report().entries().get(0).team().name());
            assertEquals(1, result.records().size());
            assertEquals("Payments", result.records().get(0).teamName());
            assertTrue(result.errors().isEmpty());
            assertTrue(result.excludedTeams().isEmpty());
        });
    }

    @Test
    @DisplayName("Ошибка одной строки даёт частичный отчёт и список исключённых команд")
    void calculate_returnsPartialReport() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Calculation result = calculate(csv(BROKEN_ROW, VALID_ROW));
            assertEquals(1, result.report().entries().size());
            assertEquals("Payments", result.report().entries().get(0).team().name());
            assertEquals(2, result.errors().get(0).line());
            assertEquals("testingTime", result.errors().get(0).column());
            assertEquals(List.of("Broken"), result.excludedTeams());
        });
    }

    @Test
    @DisplayName("Ошибка заголовка отклоняет файл целиком")
    void calculate_rejectsFileLevelError() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            InvalidCsvDataException exception = assertThrows(InvalidCsvDataException.class,
                    () -> calculate("month;year;oops\n9;2026;x\n"));
            assertEquals(0, exception.errors().get(0).line());
        });
    }

    @Test
    @DisplayName("Если ни одну команду нельзя оценить, отчёт не создаётся")
    void calculate_rejectsWhenNoTeamCanBeEvaluated() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            InvalidCsvDataException exception = assertThrows(InvalidCsvDataException.class,
                    () -> calculate(csv(BROKEN_ROW)));
            assertTrue(exception.errors().size() > 0);
        });
    }

    @Test
    @DisplayName("Файл только с заголовком отклоняется с понятной ошибкой")
    void calculate_rejectsHeaderOnlyFile() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            InvalidCsvDataException exception = assertThrows(InvalidCsvDataException.class,
                    () -> calculate(HEADER + "\n"));
            assertEquals("нет строк данных после заголовка", exception.errors().get(0).message());
        });
    }

    @Test
    @DisplayName("Некорректная кодировка даёт ошибку уровня файла")
    void calculate_reportsEncodingError() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            ReportService service = service();
            InvalidCsvDataException exception = assertThrows(InvalidCsvDataException.class,
                    () -> service.calculate(new ByteArrayInputStream(new byte[] {(byte) 0xFF, 0x41})));
            assertEquals("файл не в кодировке UTF-8", exception.errors().get(0).message());
        });
    }

    @Test
    @DisplayName("Слишком большое числовое значение отклоняется как ошибка входа")
    void calculate_rejectsTooLargeNumericValue() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String[] parts = VALID_ROW.split(";", -1);
            parts[5] = "1000001";
            String row = String.join(";", parts);
            InvalidCsvDataException exception = assertThrows(InvalidCsvDataException.class,
                    () -> calculate(csv(row)));
            assertTrue(exception.errors().stream().anyMatch(error ->
                    "prodBugs".equals(error.column()) && error.message().contains("значение слишком большое")));
        });
    }

    @Test
    @DisplayName("Сбой чтения потока даёт ошибку уровня файла")
    void calculate_reportsReadError() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            ReportService service = service();
            InputStream failing = new InputStream() {
                @Override
                public int read() throws IOException {
                    throw new IOException("сбой чтения");
                }
            };
            InvalidCsvDataException exception = assertThrows(InvalidCsvDataException.class,
                    () -> service.calculate(failing));
            assertEquals("файл не читается", exception.errors().get(0).message());
        });
    }

    @Test
    @DisplayName("Непредвиденная ошибка калькулятора пробрасывается наверх")
    void calculate_propagatesCalculatorFailure() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            ReportCalculator failing = records -> {
                throw new IllegalStateException("сбой расчёта");
            };
            ReportService service = new ReportService(failing);
            assertThrows(IllegalStateException.class, () -> service.calculate(bytes(csv(VALID_ROW))));
        });
    }

    private static Calculation calculate(String text) {
        return service().calculate(bytes(text));
    }

    private static ReportService service() {
        TeamEvaluator evaluator = new TeamEvaluator();
        return new ReportService(records -> {
            try (evaluator) {
                return evaluator.evaluateAll(records);
            }
        });
    }

    private static ByteArrayInputStream bytes(String text) {
        return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
    }
}
