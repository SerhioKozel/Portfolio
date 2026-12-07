package by.strimka;

import static by.strimka.helpers.CsvFixtures.HEADER;
import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.CsvFixtures.badRow;
import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestFiles.copyTo;
import static by.strimka.helpers.TestFiles.readJson;
import static by.strimka.helpers.TestFiles.readText;
import static by.strimka.helpers.TestFiles.writeBytesTo;
import static by.strimka.helpers.TestFiles.writeTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@Tag("e2e")
@Epic("Калькулятор качества")
@Feature("Запуск приложения")
class AppTest {

    @TempDir
    Path tempDir;

    // Строка с запятой в числе: ошибка строки, команда Broken исключается.
    private static final String BROKEN_ROW = "9;2026;Broken;Тест;BestEfforts;5;100;30;200,5;1000;50;40;1;30";

    @Test
    @DisplayName("Запуск без аргументов завершается кодом 1")
    void run_returnsOne_withoutArguments() {
        int exitCode = AppRunner.run(new String[] {});
        assertExitCodeIs(1, exitCode);
    }

    @Test
    @DisplayName("Несуществующий файл завершается кодом 1")
    void run_returnsOne_whenFileNotFound() {
        int exitCode = AppRunner.run(new String[] {tempDir.resolve("missing.csv").toString()});
        assertExitCodeIs(1, exitCode);
    }

    @Test
    @DisplayName("Образец без ошибок завершается кодом 0 и создаёт отчёт рядом со входом")
    void run_returnsZero_andWritesReport_forValidSample() {
        Path input = copyTo(Path.of("samples/valid/all-metrics-passed.csv"), tempDir);
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(0, exitCode);
        assertReportCreated("all-metrics-passed-report.json");
    }

    @Test
    @DisplayName("Некорректная критичность завершается кодом 1 без отчёта")
    void run_returnsOne_andWritesNoReport_forCriticalityError() {
        Path input = copyTo(Path.of("samples/invalid/wrong-criticality-case.csv"), tempDir);
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(1, exitCode);
        assertNoReport("wrong-criticality-case-report.json");
    }

    @Test
    @DisplayName("Команда с тремя месяцами ниже 50 % завершается кодом 2 и создаёт отчёт")
    void run_returnsTwo_whenTeamFails() {
        Path input = writeTo(tempDir, "bad-team.csv", csv(badRow(9), badRow(10), badRow(11)));
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(2, exitCode);
        assertReportCreated("bad-team-report.json");
        assertFirstTeamVerdict(readJson(tempDir.resolve("bad-team-report.json")), "FAILED");
    }

    @Test
    @DisplayName("Файл с BOM в начале читается без ошибок")
    void run_returnsZero_forFileWithBom() {
        String sample = readText(Path.of("samples/valid/all-metrics-passed.csv"));
        Path input = writeTo(tempDir, "bom-sample.csv", "﻿" + sample);
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(0, exitCode);
    }

    @Test
    @DisplayName("Файл только с заголовком завершается кодом 1 без отчёта")
    void run_returnsOne_andWritesNoReport_forHeaderOnlyFile() {
        Path input = writeTo(tempDir, "header-only.csv", HEADER + "\n");
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(1, exitCode);
        assertNoReport("header-only-report.json");
    }

    @Test
    @DisplayName("Файл не в кодировке UTF-8 завершается кодом 1 без отчёта")
    void run_returnsOne_andWritesNoReport_forNonUtf8File() {
        Path input = writeBytesTo(tempDir, "not-utf8.csv", new byte[] {(byte) 0xFF, (byte) 0xFE, 0x41});
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(1, exitCode);
        assertNoReport("not-utf8-report.json");
    }

    @Test
    @DisplayName("Слишком большое числовое значение завершается кодом 1 без отчёта")
    void run_returnsOne_andWritesNoReport_forTooLargeNumericValue() {
        String[] parts = VALID_ROW.split(";", -1);
        parts[5] = "1000001";
        Path input = writeTo(tempDir, "too-large.csv", csv(String.join(";", parts)));
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(1, exitCode);
        assertNoReport("too-large-report.json");
    }

    @Test
    @DisplayName("Внутренняя ошибка расчёта завершается кодом 4 и не создаёт отчёт")
    void run_returnsFour_whenCalculationFails() {
        Path input = writeTo(tempDir, "internal-error.csv", csv(VALID_ROW));
        by.strimka.report.ReportCalculator failing = records -> {
            throw new IllegalStateException("сбой расчёта");
        };
        int exitCode = AppRunner.run(new String[] {input.toString()}, failing);
        assertExitCodeIs(4, exitCode);
        assertNoReport("internal-error-report.json");
    }

    @Test
    @DisplayName("Ошибка строки одной команды: отчёт создан по остальным командам, код 2")
    void run_returnsTwo_andWritesPartialReport_whenOneTeamHasError() {
        Path input = writeTo(tempDir, "partial.csv", csv(BROKEN_ROW, VALID_ROW));
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(2, exitCode);
        assertOnlyPaymentsReported(readJson(tempDir.resolve("partial-report.json")));
    }

    @Test
    @DisplayName("Если ни одну команду нельзя оценить, отчёта нет, код 1")
    void run_returnsOne_andWritesNoReport_whenNoTeamCanBeEvaluated() {
        Path input = writeTo(tempDir, "none.csv", csv(BROKEN_ROW));
        int exitCode = AppRunner.run(new String[] {input.toString()});
        assertExitCodeIs(1, exitCode);
        assertNoReport("none-report.json");
    }

    @Step("Assert: код возврата {expected}")
    private static void assertExitCodeIs(int expected, int actual) {
        assertEquals(expected, actual, "неверный код возврата");
    }

    @Step("Assert: отчёт {name} создан рядом со входом")
    private void assertReportCreated(String name) {
        assertTrue(Files.exists(tempDir.resolve(name)), "нет отчёта " + name + " в " + tempDir);
    }

    @Step("Assert: отчёт {name} не создан")
    private void assertNoReport(String name) {
        assertFalse(Files.exists(tempDir.resolve(name)), "отчёт " + name + " не должен создаваться");
    }

    @Step("Assert: вердикт первой команды в JSON — {verdict}")
    private static void assertFirstTeamVerdict(JsonNode report, String verdict) {
        assertEquals(verdict, report.at("/entries/0/result/verdict").asText());
    }

    @Step("Assert: в отчёте только команда Payments")
    private static void assertOnlyPaymentsReported(JsonNode report) {
        assertEquals(1, report.at("/entries").size());
        assertEquals("Payments", report.at("/entries/0/team/name").asText());
    }
}
