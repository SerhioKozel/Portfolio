package by.strimka.web.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.web.dto.PeriodRequest;
import by.strimka.web.dto.PeriodUpdateRequest;
import by.strimka.web.dto.TeamRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class MetricRequestValidatorTest {

    private static final BigDecimal MAX = new BigDecimal("1000000");

    private final MetricRequestValidator validator = new MetricRequestValidator();

    @Test
    @DisplayName("Корректная команда не даёт ошибок")
    void validateTeam_acceptsValidTeam() {
        assertTrue(validator.validateTeam(new TeamRequest("Payments", "Платежи", "BestEfforts")).isEmpty());
    }

    @Test
    @DisplayName("Пустое название команды отклоняется")
    void validateTeam_rejectsBlankName() {
        Map<String, String> errors = validator.validateTeam(new TeamRequest("  ", "Платежи", "BestEfforts"));
        assertEquals("укажите название команды", errors.get("name"));
    }

    @Test
    @DisplayName("Слишком длинное название команды отклоняется")
    void validateTeam_rejectsLongName() {
        Map<String, String> errors = validator.validateTeam(
                new TeamRequest("x".repeat(201), "Платежи", "BestEfforts"));
        assertTrue(errors.get("name").contains("200"));
    }

    @Test
    @DisplayName("Пустое назначение команды отклоняется")
    void validateTeam_rejectsBlankPurpose() {
        Map<String, String> errors = validator.validateTeam(new TeamRequest("Payments", "", "BestEfforts"));
        assertEquals("укажите назначение команды", errors.get("purpose"));
    }

    @Test
    @DisplayName("Неизвестная критичность отклоняется")
    void validateTeam_rejectsUnknownCriticality() {
        Map<String, String> errors = validator.validateTeam(
                new TeamRequest("Payments", "Платежи", "Critical"));
        assertTrue(errors.get("criticality").contains("BestEfforts"));
    }

    @Test
    @DisplayName("Границы периода принимаются")
    void validateNewPeriod_acceptsBoundaries() {
        assertTrue(validator.validateNewPeriod(period(new BigDecimal("2020"), BigDecimal.ONE,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)).isEmpty());
        assertTrue(validator.validateNewPeriod(period(new BigDecimal("2100"), new BigDecimal("12"),
                MAX, MAX, MAX, MAX)).isEmpty());
    }

    @Test
    @DisplayName("Месяц и год вне диапазона отклоняются")
    void validateNewPeriod_rejectsPeriodOutsideRange() {
        Map<String, String> errors = validator.validateNewPeriod(period(
                new BigDecimal("2019"), new BigDecimal("13"),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO));
        assertTrue(errors.get("year").contains("2020"));
        assertTrue(errors.get("month").contains("1"));
    }

    @Test
    @DisplayName("Отрицательные и слишком большие значения отклоняются")
    void validateNewPeriod_rejectsNegativeAndTooLargeValues() {
        Map<String, String> errors = validator.validateNewPeriod(period(
                new BigDecimal("2026"), BigDecimal.ONE,
                new BigDecimal("-1"), new BigDecimal("1000001"),
                BigDecimal.ZERO, BigDecimal.ZERO));
        assertEquals("значение не может быть отрицательным", errors.get("prodBugs"));
        assertTrue(errors.get("testBugs").contains("1000000"));
    }

    @Test
    @DisplayName("Дробные счётчики отклоняются")
    void validateNewPeriod_rejectsFractionalCounters() {
        Map<String, String> errors = validator.validateNewPeriod(period(
                new BigDecimal("2026"), BigDecimal.ONE,
                new BigDecimal("1.5"), BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO));
        assertEquals("ожидалось целое число", errors.get("prodBugs"));
    }

    @Test
    @DisplayName("Сбоев не может быть больше релизов")
    void validateNewPeriod_rejectsFailuresGreaterThanReleases() {
        Map<String, String> errors = validator.validateNewPeriod(period(
                new BigDecimal("2026"), BigDecimal.ONE,
                BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("3"), new BigDecimal("4")));
        assertEquals("failures больше releases", errors.get("failures"));
    }

    @Test
    @DisplayName("Пустые обязательные поля перечисляются все")
    void validateNewPeriod_rejectsMissingFields() {
        Map<String, String> errors = validator.validateNewPeriod(
                new PeriodRequest(null, null, null, null, null, null, null, null, null, null, null));
        assertEquals(11, errors.size());
        assertFalse(errors.containsKey("unknown"));
    }

    @Test
    @DisplayName("Корректные метрики замены периода не дают ошибок")
    void validatePeriodValues_acceptsValidValues() {
        assertTrue(validator.validatePeriodValues(new PeriodUpdateRequest(
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO)).isEmpty());
    }

    @Test
    @DisplayName("Год и месяц пути проверяются отдельно")
    void validatePathPeriod_rejectsOutsideRange() {
        Map<String, String> errors = validator.validatePathPeriod(2019, 13);
        assertEquals(2, errors.size());
        assertTrue(validator.validatePathPeriod(2020, 1).isEmpty());
    }

    @Test
    @DisplayName("Ошибки полей преобразуются в DTO в порядке проверки")
    void toErrors_keepsFieldOrder() {
        Map<String, String> errors = new java.util.LinkedHashMap<>();
        errors.put("name", "одно");
        errors.put("purpose", "два");
        assertEquals(List.of("name", "purpose"),
                MetricRequestValidator.toErrors(errors).stream().map(error -> error.field()).toList());
    }

    private static PeriodRequest period(BigDecimal year, BigDecimal month, BigDecimal prodBugs,
                                        BigDecimal testBugs, BigDecimal releases, BigDecimal failures) {
        return new PeriodRequest(year, month, prodBugs, BigDecimal.ZERO, testBugs,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, releases, failures, BigDecimal.ZERO);
    }
}
