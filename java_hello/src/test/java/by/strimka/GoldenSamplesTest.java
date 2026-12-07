package by.strimka;

import static by.strimka.helpers.TestFiles.copyTo;
import static by.strimka.helpers.TestFiles.readJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import by.strimka.helpers.LogCapture;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Сквозной тест на образцах: код возврата, поля JSON и строки из EXPECTED.md.
 * Текст сообщений берётся из логов, числовые ожидания — из отчёта.
 */
@Tag("e2e")
@Epic("Калькулятор качества")
@Feature("Образцы из samples/ по EXPECTED.md")
class GoldenSamplesTest {

    private static final String CONSOLE_LOGGER = "by.strimka.output.ConsoleRenderer";

    @TempDir
    Path tempDir;

    private LogCapture logs;

    @AfterEach
    void detachLogCapture() {
        if (logs != null) {
            logs.close();
            logs = null;
        }
    }

    static Stream<Arguments> expectedOutcomes() {
        return Stream.of(
                arguments("samples/valid/all-metrics-passed.csv", 0, true, "Payments", 100.0, "PASSED"),
                arguments("samples/valid/zero-closed-tasks.csv", 0, true, "Payments", 100.0, "PASSED"),
                arguments("samples/invalid/wrong-criticality-case.csv", 1, false, null, null, null),
                arguments("samples/invalid/duplicate-period.csv", 1, false, null, null, null),
                arguments("samples/invalid/missing-mttr-column.csv", 1, false, null, null, null),
                arguments("samples/invalid/comma-decimal.csv", 1, false, null, null, null),
                arguments("samples/partial/one-team-broken.csv", 2, true, "Payments", 100.0, "PASSED"));
    }

    @ParameterizedTest(name = "{0}: код {1}, отчёт {2}")
    @MethodSource("expectedOutcomes")
    @DisplayName("Результат запуска совпадает с EXPECTED.md")
    void run_matchesExpectedMd(String sample, int expectedExitCode, boolean reportExpected,
                               String expectedTeam, Double expectedPercent, String expectedVerdict) {
        Path input = copyTo(Path.of(sample), tempDir);
        logs = LogCapture.attach(CONSOLE_LOGGER);
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(expectedExitCode, exitCode);
        if (reportExpected) {
            assertReport(readJson(tempDir.resolve(reportNameFor(input))),
                    expectedTeam, expectedPercent, expectedVerdict);
        }
        assertExpectedLogLines(sample);
    }

    // Отчёт называется как вход с суффиксом -report.json и лежит рядом с ним.
    private static String reportNameFor(Path input) {
        return input.getFileName().toString().replaceFirst("\\.csv$", "") + "-report.json";
    }

    @Step("Assert: код возврата {expected}")
    private static void assertExitCodeIs(int expected, int actual) {
        assertEquals(expected, actual, "неверный код возврата");
    }

    @Step("Assert: команда, вердикт и ИТОГ в JSON")
    private static void assertReport(JsonNode report, String team, Double percent, String verdict) {
        assertEquals(team, report.at("/entries/0/team/name").asText());
        assertEquals(verdict, report.at("/entries/0/result/verdict").asText());
        assertEquals(percent, report.at("/entries/0/result/months/0/percent").asDouble(), 1e-9);
    }

    @Step("Assert: строки из EXPECTED.md есть в логах")
    private void assertExpectedLogLines(String sample) {
        for (String line : expectedLogLines(sample)) {
            assertTrue(logs.messages().stream().anyMatch(message -> message.contains(line)),
                    "в логах нет строки: " + line);
        }
    }

    // Берём строки только из блоков кода: описание образца не является ожидаемым выводом.
    private static List<String> expectedLogLines(String sample) {
        Path expected = Path.of(sample).resolveSibling("EXPECTED.md");
        String marker = "## " + Path.of(sample).getFileName();
        try {
            String text = Files.readString(expected);
            int start = text.indexOf(marker);
            if (start < 0) {
                throw new IllegalStateException("в " + expected + " нет раздела " + marker);
            }
            int from = start + marker.length();
            int end = text.indexOf("\n## ", from);
            String section = end < 0 ? text.substring(from) : text.substring(from, end);
            List<String> lines = new ArrayList<>();
            boolean inside = false;
            for (String line : section.lines().toList()) {
                if (line.startsWith("```")) {
                    inside = !inside;
                    continue;
                }
                if (inside && !line.isBlank()) {
                    lines.add(line.trim());
                }
            }
            return lines;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
