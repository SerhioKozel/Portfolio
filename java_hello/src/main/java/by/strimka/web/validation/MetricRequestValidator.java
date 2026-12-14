package by.strimka.web.validation;

import by.strimka.domain.Criticality;
import by.strimka.validation.MetricLimits;
import by.strimka.web.dto.FieldErrorDto;
import by.strimka.web.dto.PeriodRequest;
import by.strimka.web.dto.PeriodUpdateRequest;
import by.strimka.web.dto.TeamRequest;
import by.strimka.web.exception.InvalidApiDataException;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Проверяет поля CRUD API теми же ограничениями, что и CSV. Ошибки собираются
 * по всем полям, чтобы клиент исправил запрос за один раз.
 */
@Component
public final class MetricRequestValidator {

    private static final BigDecimal MIN_MONTH = BigDecimal.valueOf(MetricLimits.MIN_MONTH);
    private static final BigDecimal MAX_MONTH = BigDecimal.valueOf(MetricLimits.MAX_MONTH);
    private static final BigDecimal MIN_YEAR = BigDecimal.valueOf(MetricLimits.MIN_YEAR);
    private static final BigDecimal MAX_YEAR = BigDecimal.valueOf(MetricLimits.MAX_YEAR);
    private static final BigDecimal MAX_VALUE = BigDecimal.valueOf(MetricLimits.MAX_NUMERIC_VALUE);

    /**
     * Проверяет данные команды. Пустая карта означает, что запрос корректен.
     */
    public Map<String, String> validateTeam(TeamRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        String name = request.name() == null ? "" : request.name().trim();
        if (name.isEmpty()) {
            errors.put("name", "укажите название команды");
        } else if (name.length() > MetricLimits.MAX_TEAM_NAME) {
            errors.put("name", "название команды длиннее " + MetricLimits.MAX_TEAM_NAME + " символов");
        }
        String purpose = request.purpose() == null ? "" : request.purpose().trim();
        if (purpose.isEmpty()) {
            errors.put("purpose", "укажите назначение команды");
        } else if (purpose.length() > MetricLimits.MAX_PURPOSE) {
            errors.put("purpose", "назначение команды длиннее " + MetricLimits.MAX_PURPOSE + " символов");
        }
        String criticality = request.criticality() == null ? "" : request.criticality().trim();
        if (criticality.isEmpty()) {
            errors.put("criticality", "укажите критичность");
        } else if (Criticality.fromCsv(criticality).isEmpty()) {
            errors.put("criticality", "допустимо BestEfforts, BusinessCritical, MissionCritical");
        }
        return errors;
    }

    /**
     * Проверяет новый период: год, месяц и все метрики.
     */
    public Map<String, String> validateNewPeriod(PeriodRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        checkInteger(errors, "year", request.year());
        if (request.year() != null && isInteger(request.year())) {
            checkRange(errors, "year", request.year(), MIN_YEAR, MAX_YEAR);
        }
        checkInteger(errors, "month", request.month());
        if (request.month() != null && isInteger(request.month())) {
            checkRange(errors, "month", request.month(), MIN_MONTH, MAX_MONTH);
        }
        checkMetrics(errors, request.prodBugs(), request.closedTasks(), request.testBugs(),
                request.testingTime(), request.leadTime(), request.changesLeadTime(),
                request.releases(), request.failures(), request.mttr());
        return errors;
    }

    /**
     * Проверяет метрики при замене существующего периода.
     */
    public Map<String, String> validatePeriodValues(PeriodUpdateRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        checkMetrics(errors, request.prodBugs(), request.closedTasks(), request.testBugs(),
                request.testingTime(), request.leadTime(), request.changesLeadTime(),
                request.releases(), request.failures(), request.mttr());
        return errors;
    }

    /**
     * Проверяет год и месяц из пути запроса.
     */
    public Map<String, String> validatePathPeriod(int year, int month) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (year < MetricLimits.MIN_YEAR || year > MetricLimits.MAX_YEAR) {
            errors.put("year", "ожидалось от " + MetricLimits.MIN_YEAR + " до " + MetricLimits.MAX_YEAR);
        }
        if (month < MetricLimits.MIN_MONTH || month > MetricLimits.MAX_MONTH) {
            errors.put("month", "ожидалось от " + MetricLimits.MIN_MONTH + " до " + MetricLimits.MAX_MONTH);
        }
        return errors;
    }

    /**
     * Преобразует ошибки полей в DTO ответа.
     */
    public static List<FieldErrorDto> toErrors(Map<String, String> errors) {
        return errors.entrySet().stream()
                .map(entry -> new FieldErrorDto(entry.getKey(), entry.getValue()))
                .toList();
    }

    /**
     * Бросает {@link InvalidApiDataException}, если проверка нашла ошибки.
     */
    public static void requireEmpty(Map<String, String> errors) {
        if (!errors.isEmpty()) {
            throw new InvalidApiDataException(toErrors(errors));
        }
    }

    private static void checkMetrics(Map<String, String> errors,
                                     BigDecimal prodBugs, BigDecimal closedTasks, BigDecimal testBugs,
                                     BigDecimal testingTime, BigDecimal leadTime, BigDecimal changesLeadTime,
                                     BigDecimal releases, BigDecimal failures, BigDecimal mttr) {
        checkCount(errors, "prodBugs", prodBugs);
        checkCount(errors, "closedTasks", closedTasks);
        checkCount(errors, "testBugs", testBugs);
        checkDecimal(errors, "testingTime", testingTime);
        checkDecimal(errors, "leadTime", leadTime);
        checkDecimal(errors, "changesLeadTime", changesLeadTime);
        checkCount(errors, "releases", releases);
        checkCount(errors, "failures", failures);
        checkDecimal(errors, "mttr", mttr);
        if (isCount(releases) && isCount(failures) && failures.compareTo(releases) > 0) {
            errors.put("failures", "failures больше releases");
        }
    }

    private static void checkCount(Map<String, String> errors, String field, BigDecimal value) {
        if (value == null) {
            errors.put(field, "значение пустое");
        } else if (!isInteger(value)) {
            errors.put(field, "ожидалось целое число");
        } else if (value.signum() < 0) {
            errors.put(field, "значение не может быть отрицательным");
        } else {
            checkRange(errors, field, value, BigDecimal.ZERO, MAX_VALUE);
        }
    }

    private static void checkDecimal(Map<String, String> errors, String field, BigDecimal value) {
        if (value == null) {
            errors.put(field, "значение пустое");
        } else if (value.signum() < 0) {
            errors.put(field, "значение не может быть отрицательным");
        } else if (value.compareTo(MAX_VALUE) > 0) {
            errors.put(field, "значение слишком большое: максимум " + MetricLimits.MAX_NUMERIC_VALUE);
        }
    }

    private static void checkInteger(Map<String, String> errors, String field, BigDecimal value) {
        if (value == null) {
            errors.put(field, "значение пустое");
        } else if (!isInteger(value)) {
            errors.put(field, "ожидалось целое число");
        } else if (value.signum() < 0) {
            errors.put(field, "значение не может быть отрицательным");
        }
    }

    private static void checkRange(Map<String, String> errors, String field, BigDecimal value,
                                   BigDecimal min, BigDecimal max) {
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            errors.put(field, "ожидалось от " + min.toPlainString() + " до " + max.toPlainString());
        }
    }

    private static boolean isCount(BigDecimal value) {
        return value != null && isInteger(value) && value.signum() >= 0 && value.compareTo(MAX_VALUE) <= 0;
    }

    private static boolean isInteger(BigDecimal value) {
        return value.stripTrailingZeros().scale() <= 0;
    }
}
