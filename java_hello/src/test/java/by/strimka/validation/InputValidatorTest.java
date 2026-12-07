package by.strimka.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.CsvFixtures;
import by.strimka.input.CsvReadError;
import by.strimka.input.CsvReader;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("unit")
@Epic("Калькулятор качества")
@Feature("Валидация входных данных")
class InputValidatorTest {

    static final String HEADER = CsvFixtures.HEADER;
    static final String ROW = CsvFixtures.VALID_ROW;

    // Лямбды Allure.step не объявляют checked-исключений, поэтому IOException оборачиваем здесь.
    static ValidationResult validate(String rows) {
        try {
            return InputValidator.validate(CsvReader.read(new StringReader(HEADER + "\n" + rows)));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** Подменяет одно значение в строке ROW по индексу колонки (0 = month). */
    static String withValue(int index, String value) {
        String[] parts = ROW.split(";", -1);
        parts[index] = value;
        return String.join(";", parts);
    }

    @Test
    @DisplayName("Валидная строка проходит проверку и создает запись")
    void validate_acceptsValidRow() {
        Allure.step("Act: валидная строка проходит проверку и создает запись", step -> {
            ValidationResult result = validate(ROW);
            Allure.step("Assert: ошибок нет", s -> {
                assertTrue(result.isValid());
            });
            Allure.step("Assert: создана одна запись", s -> {
                assertEquals(1, result.records().size());
            });
        });
    }

    @Test
    @DisplayName("Ненулевые релизы при нулевых сбоях проходят проверку")
    void validate_acceptsReleasesFiveAndFailuresZero_p5() {
        Allure.step("Act: ненулевые релизы при нулевых сбоях проходят проверку", step -> {
            ValidationResult result = validate(withValue(11, "5").replace(";1;30", ";0;30"));
            Allure.step("Assert: ошибок нет", s -> {
                assertTrue(result.isValid());
            });
        });
    }

    @Test
    @DisplayName("Отрицательный счётчик — ошибка строки")
    void validate_reportsNegativeValue() {
        Allure.step("Act: отрицательный счётчик — ошибка строки", step -> {
            ValidationResult result = validate(withValue(5, "-1"));
            Allure.step("Assert: строка 2, колонка prodBugs: значение отрицательное", s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(2, "prodBugs", "значение не может быть отрицательным")));
            });
        });
    }

    @Test
    @DisplayName("Слишком большое числовое значение — ошибка строки")
    void validate_reportsTooLargeValue() {
        Allure.step("Act: слишком большое числовое значение — ошибка строки", step -> {
            ValidationResult result = validate(withValue(5, "1000001"));
            Allure.step("Assert: строка 2, колонка prodBugs: значение слишком большое", s -> {
                assertTrue(result.errors().stream().anyMatch(error ->
                        error.line() == 2
                                && "prodBugs".equals(error.column())
                                && error.message().contains("значение слишком большое")));
            });
        });
    }

    @Test
    @DisplayName("Пустое значение — ошибка строки")
    void validate_reportsEmptyValue() {
        Allure.step("Act: пустое значение — ошибка строки", step -> {
            ValidationResult result = validate(withValue(5, ""));
            Allure.step("Assert: строка 2, колонка prodBugs: значение пустое", s -> {
                assertTrue(result.errors().contains(new CsvReadError(2, "prodBugs", "значение пустое")));
            });
        });
    }

    @ParameterizedTest
    @DisplayName("Месяц вне диапазона 1–12 — ошибка строки")
    @CsvSource({"0", "13"})
    void validate_reportsMonthOutOfRange(String month) {
        Allure.step("Act: месяц " + month + " вне диапазона 1–12 — ошибка строки", step -> {
            ValidationResult result = validate(withValue(0, month));
            Allure.step("Assert: строка 2, колонка month, диапазон 1–12", s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(2, "month", "ожидалось от 1 до 12, получено " + month)));
            });
        });
    }

    @Test
    @DisplayName("Год вне диапазона 2020–2100 — ошибка строки")
    void validate_reportsYearOutOfRange() {
        Allure.step("Act: год вне диапазона 2020–2100 — ошибка строки", step -> {
            ValidationResult result = validate(withValue(1, "2019"));
            Allure.step("Assert: строка 2, колонка year, диапазон 2020–2100", s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(2, "year", "ожидалось от 2020 до 2100, получено 2019")));
            });
        });
    }

    @Test
    @DisplayName("Критичность в неверном регистре — ошибка с перечнем допустимых значений")
    void validate_reportsWrongCriticalityCase() {
        Allure.step("Act: критичность в неверном регистре — ошибка с перечнем допустимых значений", step -> {
            ValidationResult result = validate(withValue(4, "bestEfforts"));
            Allure.step("Assert: допустимые значения перечислены в тексте ошибки", s -> {
                assertTrue(result.errors().contains(new CsvReadError(2, "criticality",
                        "допустимо BestEfforts, BusinessCritical, MissionCritical; получено «bestEfforts»")));
            });
        });
    }

    @Test
    @DisplayName("Повтор команды и месяца — ошибка строки со ссылкой на первую")
    void validate_reportsDuplicatePeriod() {
        Allure.step("Act: повтор команды и месяца — ошибка строки со ссылкой на первую", step -> {
            ValidationResult result = validate(ROW + "\n" + ROW);
            Allure.step("Assert: строка 3 ссылается на строку 2", s -> {
                assertTrue(result.errors().contains(new CsvReadError(3, null,
                        "дубликат команды «Payments» за 9/2026 (впервые в строке 2)")));
            });
        });
    }

    @Test
    @DisplayName("Другое назначение у той же команды — ошибка строки")
    void validate_reportsPurposeMismatchWithinTeam() {
        Allure.step("Act: другое назначение у той же команды — ошибка строки", step -> {
            ValidationResult result = validate(ROW + "\n" + withValue(0, "10").replace("Платежи", "Карты"));
            Allure.step("Assert: строка 3, колонка purpose", s -> {
                assertTrue(result.errors().contains(new CsvReadError(3, "purpose",
                        "у команды «Payments» назначение отличается от строки 2")));
            });
        });
    }

    @Test
    @DisplayName("closedTasks = 0 не ошибка входа: значение определит расчёт")
    void validate_acceptsZeroClosedTasks() {
        Allure.step("Act: closedTasks = 0 проходит проверку", step -> {
            ValidationResult result = validate(withValue(6, "0"));
            Allure.step("Assert: ошибок нет, запись создана", s -> {
                assertTrue(result.isValid());
                assertEquals(1, result.records().size());
            });
        });
    }

    @Test
    @DisplayName("prodBugs = 0 и testBugs = 0 проходят проверку: протекание будет 0 %")
    void validate_acceptsZeroTotalBugs() {
        Allure.step("Act: prodBugs = 0 и testBugs = 0 проходят проверку", step -> {
            String[] parts = ROW.split(";", -1);
            parts[5] = "0";
            parts[7] = "0";
            ValidationResult result = validate(String.join(";", parts));
            Allure.step("Assert: ошибок нет, запись создана", s -> {
                assertTrue(result.isValid());
                assertEquals(1, result.records().size());
            });
        });
    }

    @Test
    @DisplayName("Баги больше закрытых задач проходят проверку: доля больше 100 % — не ошибка входа")
    void validate_acceptsBugsAboveClosedTasks() {
        Allure.step("Act: prodBugs и testBugs больше closedTasks проходят проверку", step -> {
            String[] parts = ROW.split(";", -1);
            parts[5] = "15";
            parts[6] = "10";
            parts[7] = "30";
            ValidationResult result = validate(String.join(";", parts));
            Allure.step("Assert: ошибок нет, запись создана", s -> {
                assertTrue(result.isValid());
                assertEquals(1, result.records().size());
            });
        });
    }

    @Test
    @DisplayName("leadTime = 0 не ошибка входа: значение определит расчёт")
    void validate_acceptsZeroLeadTime() {
        Allure.step("Act: leadTime = 0 проходит проверку", step -> {
            ValidationResult result = validate(withValue(9, "0"));
            Allure.step("Assert: ошибок нет, запись создана", s -> {
                assertTrue(result.isValid());
                assertEquals(1, result.records().size());
            });
        });
    }

    @Test
    @DisplayName("releases = 0 при сбоях — ошибка строки: сбоев не может быть больше релизов")
    void validate_reportsFailuresWithZeroReleases() {
        Allure.step("Act: releases = 0 при failures = 1 — ошибка целостности", step -> {
            ValidationResult result = validate(withValue(11, "0"));
            Allure.step("Assert: сообщение о сбоях больше релизов, команда исключена", s -> {
                assertTrue(result.errors().contains(new CsvReadError(2, null, "failures больше releases")));
                assertEquals(List.of("Payments"), result.excludedTeams());
            });
        });
    }

    @Test
    @DisplayName("releases = 0 и failures = 0 — месяц без релизов принимается")
    void validate_acceptsZeroReleasesWithoutFailures() {
        Allure.step("Act: месяц без релизов и без сбоев проходит проверку", step -> {
            String[] parts = ROW.split(";", -1);
            parts[11] = "0";
            parts[12] = "0";
            ValidationResult result = validate(String.join(";", parts));
            Allure.step("Assert: ошибок нет, запись создана", s -> {
                assertTrue(result.isValid());
                assertEquals(1, result.records().size());
            });
        });
    }

    @Test
    @DisplayName("failures больше releases — ошибка строки")
    void validate_reportsFailuresAboveReleases() {
        Allure.step("Act: failures больше releases — ошибка строки", step -> {
            ValidationResult result = validate(ROW.replace(";40;1;30", ";1;2;30"));
            Allure.step("Assert: строка 2: failures больше releases", s -> {
                assertTrue(result.errors().contains(new CsvReadError(2, null, "failures больше releases")));
            });
        });
    }

    @Test
    @DisplayName("Ошибки из разных строк попадают в результат все сразу")
    void validate_reportsErrorsFromAllRows() {
        Allure.step("Act: строка 2 с prodBugs = -1, строка 3 корректна, строка 4 с месяцем 13", step -> {
            ValidationResult result = validate(withValue(5, "-1") + "\n" + withValue(0, "10") + "\n"
                    + withValue(0, "13"));
            Allure.step("Assert: ошибка отрицательного prodBugs в строке 2", s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(2, "prodBugs", "значение не может быть отрицательным")));
            });
            Allure.step("Assert: ошибка месяца в строке 4", s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(4, "month", "ожидалось от 1 до 12, получено 13")));
            });
        });
    }

    @Test
    @DisplayName("Повтор команды и месяца в конце файла — ошибка последней строки со ссылкой на первую")
    void validate_reportsDuplicateAtEndOfFile() {
        Allure.step("Act: строка 2 и строка 3 разные, строка 4 повторяет строку 2", step -> {
            ValidationResult result = validate(ROW + "\n" + withValue(0, "10") + "\n" + ROW);
            Allure.step("Assert: ошибка дубликата в строке 4 ссылается на строку 2", s -> {
                assertTrue(result.errors().contains(new CsvReadError(4, null,
                        "дубликат команды «Payments» за 9/2026 (впервые в строке 2)")));
            });
            Allure.step("Assert: файл не проходит валидацию", s -> {
                assertFalse(result.isValid());
            });
        });
    }

    @Test
    @DisplayName("Повтор и отрицательный счётчик в одной строке дают две ошибки")
    void validate_reportsDuplicateAndNegativeValueInSameRow() {
        Allure.step("Act: строка 3 повторяет строку 2 и содержит prodBugs = -1", step -> {
            ValidationResult result = validate(ROW + "\n" + withValue(5, "-1"));
            Allure.step("Assert: ошибка отрицательного prodBugs в строке 3", s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(3, "prodBugs", "значение не может быть отрицательным")));
            });
            Allure.step("Assert: ошибка дубликата в строке 3", s -> {
                assertTrue(result.errors().contains(new CsvReadError(3, null,
                        "дубликат команды «Payments» за 9/2026 (впервые в строке 2)")));
            });
        });
    }

    @Test
    @DisplayName("Повтор строк с месяцем 13 не считается дубликатом: ключ невалиден")
    void validate_doesNotReportDuplicateForInvalidMonthKey() {
        Allure.step("Act: две строки команды Payments с месяцем 13", step -> {
            ValidationResult result = validate(withValue(0, "13") + "\n" + withValue(0, "13"));
            Allure.step("Assert: ошибка месяца в строке 2", s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(2, "month", "ожидалось от 1 до 12, получено 13")));
            });
            Allure.step("Assert: ошибки дубликата нет", s -> {
                assertFalse(result.errors().contains(new CsvReadError(3, null,
                        "дубликат команды «Payments» за 13/2026 (впервые в строке 2)")));
            });
        });
    }

    @Test
    @DisplayName("Ошибка строки исключает только её команду, остальные команды оцениваются")
    void validate_excludesOnlyTeamWithError() {
        Allure.step("Act: строка с запятой в одной команде, вторая команда корректна", step -> {
            String bad = "9;2026;Payments;Платежи;BestEfforts;5;100;30;200,5;1000;50;40;1;30";
            String good = "9;2026;Other;Прочие;BestEfforts;5;100;30;200;1000;50;40;1;30";
            ValidationResult result = validate(bad + "\n" + good);
            Allure.step("Assert: ошибка строки 2 есть, оценена только команда Other", s -> {
                assertTrue(result.errors().contains(new CsvReadError(2, "testingTime",
                        "используйте точку, получено «200,5»")));
                assertEquals(1, result.records().size());
                assertEquals("Other", result.records().get(0).teamName());
                assertEquals(List.of("Payments"), result.excludedTeams());
            });
        });
    }

    @Test
    @DisplayName("Строка с неверным числом полей исключает свою команду, остальные оцениваются")
    void validate_excludesTeamWithWrongFieldCount() {
        Allure.step("Act: лишнее поле у Payments, вторая команда корректна", step -> {
            String bad = ROW + ";extra";
            String good = "9;2026;Other;Прочие;BestEfforts;5;100;30;200;1000;50;40;1;30";
            ValidationResult result = validate(bad + "\n" + good);
            Allure.step("Assert: ошибка числа полей, оценена только команда Other", s -> {
                assertTrue(result.errors().contains(new CsvReadError(2, null,
                        "ожидалось полей 14, получено 15")));
                assertEquals(1, result.records().size());
                assertEquals("Other", result.records().get(0).teamName());
                assertEquals(List.of("Payments"), result.excludedTeams());
            });
        });
    }

    @Test
    @DisplayName("Строка без названия команды даёт пустой результат: это ошибка файла")
    void validate_returnsNoRecords_whenTeamNameIsEmpty() {
        Allure.step("Act: пустое название команды в одной строке, вторая строка корректна", step -> {
            String unnamed = "9;2026;;Платежи;BestEfforts;5;100;30;200;1000;50;40;1;30";
            ValidationResult result = validate(unnamed + "\n" + ROW);
            Allure.step("Assert: записей нет, есть ошибка пустого названия", s -> {
                assertTrue(result.records().isEmpty());
                assertTrue(result.errors().contains(new CsvReadError(2, "teamName", "значение пустое")));
            });
        });
    }

    @ParameterizedTest
    @DisplayName("Месяцы 1 и 12 входят в допустимый диапазон")
    @CsvSource({"1", "12"})
    void validate_acceptsBoundaryMonth(String month) {
        Allure.step("Act: месяц " + month + " проходит проверку", step -> {
            ValidationResult result = validate(withValue(0, month));
            Allure.step("Assert: ошибок нет", s -> {
                assertTrue(result.isValid());
            });
        });
    }

    @ParameterizedTest
    @DisplayName("Годы 2020 и 2100 входят в допустимый диапазон")
    @CsvSource({"2020", "2100"})
    void validate_acceptsBoundaryYear(String year) {
        Allure.step("Act: год " + year + " проходит проверку", step -> {
            ValidationResult result = validate(withValue(1, year));
            Allure.step("Assert: ошибок нет", s -> {
                assertTrue(result.isValid());
            });
        });
    }

    @ParameterizedTest
    @DisplayName("Пустое значение любого обязательного поля даёт ошибку")
    @CsvSource({
            "0, month", "1, year", "2, teamName", "3, purpose", "4, criticality",
            "5, prodBugs", "6, closedTasks", "7, testBugs", "8, testingTime",
            "9, leadTime", "10, changesLeadTime", "11, releases", "12, failures", "13, mttr"
    })
    void validate_reportsEmptyValueForEveryRequiredField(int index, String column) {
        Allure.step("Act: пустое поле " + column, step -> {
            ValidationResult result = validate(withValue(index, ""));
            Allure.step("Assert: ошибка пустого значения в колонке " + column, s -> {
                assertTrue(result.errors().contains(new CsvReadError(2, column, "значение пустое")));
            });
        });
    }

    @ParameterizedTest
    @DisplayName("Отрицательное значение любого числового поля даёт ошибку")
    @CsvSource({
            "5, prodBugs", "6, closedTasks", "7, testBugs", "8, testingTime",
            "9, leadTime", "10, changesLeadTime", "11, releases", "12, failures", "13, mttr"
    })
    void validate_reportsNegativeValueForEveryNumericField(int index, String column) {
        Allure.step("Act: отрицательное поле " + column, step -> {
            ValidationResult result = validate(withValue(index, "-1"));
            Allure.step("Assert: ошибка отрицательного значения в колонке " + column, s -> {
                assertTrue(result.errors().contains(
                        new CsvReadError(2, column, "значение не может быть отрицательным")));
            });
        });
    }

    @Test
    @DisplayName("Разная критичность у команды — ошибка строки")
    void validate_reportsCriticalityMismatchWithinTeam() {
        Allure.step("Act: у Payments в строке 3 другая критичность", step -> {
            String[] parts = ROW.split(";", -1);
            parts[0] = "10";
            parts[4] = "MissionCritical";
            ValidationResult result = validate(ROW + "\n" + String.join(";", parts));
            Allure.step("Assert: строка 3, колонка criticality", s -> {
                assertTrue(result.errors().contains(new CsvReadError(3, "criticality",
                        "у команды «Payments» критичность отличается от строки 2")));
            });
        });
    }

    @ParameterizedTest
    @DisplayName("Дубликат за граничный месяц или год — ошибка")
    @CsvSource({
            "0, 1, 1, 2026", "0, 12, 12, 2026",
            "1, 2020, 9, 2020", "1, 2100, 9, 2100"
    })
    void validate_reportsDuplicateForBoundaryPeriod(int index, String value, int month, int year) {
        Allure.step("Act: две строки с " + value + " в колонке " + index, step -> {
            String row = withValue(index, value);
            ValidationResult result = validate(row + "\n" + row);
            Allure.step("Assert: дубликат за " + month + "/" + year, s -> {
                assertTrue(result.errors().contains(new CsvReadError(3, null,
                        "дубликат команды «Payments» за " + month + "/" + year
                                + " (впервые в строке 2)")));
            });
        });
    }

    @Test
    @DisplayName("Ошибки одной строки сортируются по колонке")
    void validate_sortsErrorsByColumn() {
        Allure.step("Act: месяц 13 и критичность в неверном регистре", step -> {
            String[] parts = ROW.split(";", -1);
            parts[0] = "13";
            parts[4] = "bestEfforts";
            ValidationResult result = validate(String.join(";", parts));
            Allure.step("Assert: месяц идёт раньше критичности", s -> {
                assertEquals(new CsvReadError(2, "month", "ожидалось от 1 до 12, получено 13"),
                        result.errors().get(0));
                assertEquals(new CsvReadError(2, "criticality",
                        "допустимо BestEfforts, BusinessCritical, MissionCritical; получено «bestEfforts»"),
                        result.errors().get(1));
            });
        });
    }

    @Test
    @DisplayName("Ошибка уровня строки идёт раньше ошибки колонки")
    void validate_sortsRowLevelErrorBeforeColumnError() {
        Allure.step("Act: месяц 13 и failures больше releases", step -> {
            String[] parts = ROW.split(";", -1);
            parts[0] = "13";
            parts[11] = "1";
            parts[12] = "2";
            ValidationResult result = validate(String.join(";", parts));
            Allure.step("Assert: сначала ошибка уровня строки, затем колонка month", s -> {
                assertEquals(new CsvReadError(2, null, "failures больше releases"),
                        result.errors().get(0));
                assertEquals(new CsvReadError(2, "month", "ожидалось от 1 до 12, получено 13"),
                        result.errors().get(1));
            });
        });
    }
}
