package by.strimka.validation;

import by.strimka.domain.Criticality;
import by.strimka.domain.PeriodRecord;
import by.strimka.exception.InvalidInputException;
import by.strimka.input.CsvColumns;
import by.strimka.input.CsvReadError;
import by.strimka.input.CsvReadResult;
import by.strimka.input.CsvRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Проверка записей после разбора: обязательные поля, допустимые значения, диапазоны,
 * связи между полями и уникальность команды за период. Все ошибки собираются, проверка не останавливается
 * на первой.
 * Правило исключения: строка с ошибкой исключает из оценки команду этой строки целиком.
 * Остальные команды проверяются и оцениваются. Строка без названия команды не относится ни к одной
 * команде, поэтому результат пуст: это ошибка файла.
 */
public final class InputValidator {

    // Диапазоны отсекают явные опечатки (например, год 0025 или месяц 13).
    private static final int MIN_MONTH = 1;
    private static final int MAX_MONTH = 12;
    private static final int MIN_YEAR = 2020;
    private static final int MAX_YEAR = 2100;
    // Верхняя граница числовых полей метрик: отсеивает абсурдные значения и переполнение.
    private static final double MAX_NUMERIC_VALUE = 1_000_000d;

    private InputValidator() {
    }

    /**
     * Возвращает записи команд, которые можно оценить, все ошибки и список исключённых команд.
     * Если есть строка без названия команды, записи пусты.
     */
    public static ValidationResult validate(CsvReadResult read) {
        List<CsvReadError> errors = new ArrayList<>(read.errors());
        Set<Long> readErrorLines = linesWithErrors(read.errors());
        Set<String> excluded = new LinkedHashSet<>();

        boolean unattributed = false;
        for (CsvRow row : read.rows()) {
            if (row.getTeamName() == null) {
                unattributed = true;
            }
        }

        for (CsvRow row : read.rows()) {
            // Строка с ошибкой разбора уже описана в read.errors(): повторно её не проверяем, а команду исключаем.
            if (readErrorLines.contains(row.getLineNumber())) {
                if (row.getTeamName() != null) {
                    excluded.add(row.getTeamName());
                }
                continue;
            }
            int before = errors.size();
            checkRow(row, errors);
            if (errors.size() > before && row.getTeamName() != null) {
                excluded.add(row.getTeamName());
            }
        }
        // Межстрочные проверки требуют видеть все строки сразу.
        checkTeams(read.rows(), errors, excluded);

        // Сортировка по номеру строки, затем по колонке: ошибки выводятся в порядке файла.
        errors.sort(Comparator
                .comparingLong(CsvReadError::line)
                .thenComparingInt(error -> columnRank(error.column())));

        if (unattributed) {
            return new ValidationResult(List.of(), errors, List.copyOf(excluded));
        }
        // Записи только команд без ошибок: команда с любой ошибкой в excluded целиком.
        List<PeriodRecord> records = new ArrayList<>();
        for (CsvRow row : read.rows()) {
            if (!excluded.contains(row.getTeamName())) {
                records.add(toRecord(row));
            }
        }
        return new ValidationResult(records, errors, List.copyOf(excluded));
    }

    // Номера строк, в которых уже есть ошибка разбора (line = 0 — ошибка файла, строки не касается).
    private static Set<Long> linesWithErrors(List<CsvReadError> errors) {
        Set<Long> lines = new LinkedHashSet<>();
        for (CsvReadError error : errors) {
            if (error.line() > 0) {
                lines.add(error.line());
            }
        }
        return lines;
    }

    /**
     * Проверки одной строки: наличие значений, допустимые значения, диапазоны и знак.
     * Проверки связей между полями — в checkLogic.
     */
    private static void checkRow(CsvRow row, List<CsvReadError> errors) {
        long line = row.getLineNumber();

        // Сначала проверяем наличие значений. Остальные проверки пропускают null,
        // чтобы не выводить вторичные ошибки по пустому полю.
        requireValue(row.getMonth(), line, "month", errors);
        requireValue(row.getYear(), line, "year", errors);
        requireValue(row.getTeamName(), line, "teamName", errors);
        requireValue(row.getPurpose(), line, "purpose", errors);
        requireValue(row.getCriticality(), line, "criticality", errors);
        requireValue(row.getProdBugs(), line, "prodBugs", errors);
        requireValue(row.getClosedTasks(), line, "closedTasks", errors);
        requireValue(row.getTestBugs(), line, "testBugs", errors);
        requireValue(row.getTestingTime(), line, "testingTime", errors);
        requireValue(row.getLeadTime(), line, "leadTime", errors);
        requireValue(row.getChangesLeadTime(), line, "changesLeadTime", errors);
        requireValue(row.getReleases(), line, "releases", errors);
        requireValue(row.getFailures(), line, "failures", errors);
        requireValue(row.getMttr(), line, "mttr", errors);

        // Список допустимых значений в тексте сообщения должен совпадать с enum Criticality.
        if (row.getCriticality() != null && Criticality.fromCsv(row.getCriticality()).isEmpty()) {
            errors.add(new CsvReadError(line, "criticality",
                    "допустимо BestEfforts, BusinessCritical, MissionCritical; получено «"
                            + row.getCriticality() + "»"));
        }
        if (row.getMonth() != null && (row.getMonth() < MIN_MONTH || row.getMonth() > MAX_MONTH)) {
            errors.add(new CsvReadError(line, "month",
                    "ожидалось от " + MIN_MONTH + " до " + MAX_MONTH + ", получено " + row.getMonth()));
        }
        if (row.getYear() != null && (row.getYear() < MIN_YEAR || row.getYear() > MAX_YEAR)) {
            errors.add(new CsvReadError(line, "year",
                    "ожидалось от " + MIN_YEAR + " до " + MAX_YEAR + ", получено " + row.getYear()));
        }

        checkNonNegative(row.getProdBugs(), line, "prodBugs", errors);
        checkNonNegative(row.getClosedTasks(), line, "closedTasks", errors);
        checkNonNegative(row.getTestBugs(), line, "testBugs", errors);
        checkNonNegative(row.getTestingTime(), line, "testingTime", errors);
        checkNonNegative(row.getLeadTime(), line, "leadTime", errors);
        checkNonNegative(row.getChangesLeadTime(), line, "changesLeadTime", errors);
        checkNonNegative(row.getReleases(), line, "releases", errors);
        checkNonNegative(row.getFailures(), line, "failures", errors);
        checkNonNegative(row.getMttr(), line, "mttr", errors);

        checkLogic(row, line, errors);
    }

    /**
     * Связи между полями строки. Здесь проверяется только целостность: сбоев не может быть больше релизов.
     * Нулевые знаменатели не проверяются: их значения определяет расчёт (см. Utils.ratioPercent).
     * Доли багов относительно закрытых задач тоже не проверяются: доля больше 100 % законна.
     */
    private static void checkLogic(CsvRow row, long line, List<CsvReadError> errors) {
        Integer releases = row.getReleases();
        Integer failures = row.getFailures();
        if (failures != null && releases != null && failures > releases) {
            errors.add(new CsvReadError(line, null, "failures больше releases"));
        }
    }

    /**
     * Проверки между строками: одна команда не может иметь два набора данных за один месяц,
     * а назначение и критичность одной команды должны совпадать во всех строках.
     * Команда с нарушением исключается из оценки целиком.
     */
    private static void checkTeams(List<CsvRow> rows, List<CsvReadError> errors, Set<String> excluded) {
        Map<String, CsvRow> byPeriod = new HashMap<>();
        Map<String, CsvRow> firstByTeam = new HashMap<>();
        for (CsvRow row : rows) {
            // Строки без ключевых полей пропускаем: пустые значения уже отмечены ошибкой.
            if (row.getTeamName() == null || row.getMonth() == null || row.getYear() == null) {
                continue;
            }
            // Дубликат ищем только по корректному ключу. Строка с месяцем 13 или годом вне диапазона
            // уже отмечена ошибкой диапазона, и её пара не должна давать ложный дубликат.
            if (hasValidPeriod(row)) {
                String periodKey = row.getTeamName() + "|" + row.getYear() + "|" + row.getMonth();
                CsvRow earlier = byPeriod.putIfAbsent(periodKey, row);
                if (earlier != null) {
                    errors.add(new CsvReadError(row.getLineNumber(), null,
                            "дубликат команды «" + row.getTeamName() + "» за " + row.getMonth() + "/"
                                    + row.getYear() + " (впервые в строке " + earlier.getLineNumber() + ")"));
                    excluded.add(row.getTeamName());
                    continue;
                }
            }

            CsvRow first = firstByTeam.putIfAbsent(row.getTeamName(), row);
            if (first == null) {
                continue;
            }
            if (row.getPurpose() != null && first.getPurpose() != null
                    && !row.getPurpose().equals(first.getPurpose())) {
                errors.add(new CsvReadError(row.getLineNumber(), "purpose",
                        "у команды «" + row.getTeamName() + "» назначение отличается от строки "
                                + first.getLineNumber()));
                excluded.add(row.getTeamName());
            }
            if (row.getCriticality() != null && first.getCriticality() != null
                    && !row.getCriticality().equals(first.getCriticality())) {
                errors.add(new CsvReadError(row.getLineNumber(), "criticality",
                        "у команды «" + row.getTeamName() + "» критичность отличается от строки "
                                + first.getLineNumber()));
                excluded.add(row.getTeamName());
            }
        }
    }

    /**
     * Месяц и год в допустимых диапазонах. Вызывается только после проверки на null.
     */
    private static boolean hasValidPeriod(CsvRow row) {
        return row.getMonth() >= MIN_MONTH && row.getMonth() <= MAX_MONTH
                && row.getYear() >= MIN_YEAR && row.getYear() <= MAX_YEAR;
    }

    /**
     * Перевод строки в доменную запись. Критичность уже проверена тем же набором допустимых
     * значений, а поля без null проверены в checkRow; нарушение инварианта — внутренняя ошибка.
     */
    private static PeriodRecord toRecord(CsvRow row) {
        String rawCriticality = row.getCriticality();
        Criticality criticality = Criticality.fromCsv(rawCriticality)
                .orElseThrow(() -> new InvalidInputException(
                        "неизвестная критичность «" + rawCriticality + "» в строке "
                                + row.getLineNumber()));
        return new PeriodRecord(
                row.getYear(),
                row.getMonth(),
                row.getTeamName(),
                row.getPurpose(),
                criticality,
                row.getProdBugs(),
                row.getClosedTasks(),
                row.getTestBugs(),
                row.getTestingTime(),
                row.getLeadTime(),
                row.getChangesLeadTime(),
                row.getReleases(),
                row.getFailures(),
                row.getMttr());
    }

    /**
     * Фиксирует пустое значение. Параметр Object позволяет использовать метод для любого типа поля.
     */
    private static void requireValue(Object value, long line, String column, List<CsvReadError> errors) {
        if (value == null) {
            errors.add(new CsvReadError(line, column, "значение пустое"));
        }
    }

    /**
     * Счётчики и время не могут быть отрицательными и не могут превышать верхнюю границу.
     */
    private static void checkNonNegative(Number value, long line, String column, List<CsvReadError> errors) {
        if (value == null) {
            return;
        }
        double numeric = value.doubleValue();
        if (!Double.isFinite(numeric)) {
            errors.add(new CsvReadError(line, column, "значение не является конечным числом"));
            return;
        }
        if (numeric < 0) {
            errors.add(new CsvReadError(line, column, "значение не может быть отрицательным"));
            return;
        }
        if (numeric > MAX_NUMERIC_VALUE) {
            errors.add(new CsvReadError(line, column,
                    "значение слишком большое: максимум " + (long) MAX_NUMERIC_VALUE + ", получено " + value));
        }
    }

    /**
     * Позиция колонки в CsvColumns. Ошибки уровня строки (column == null) идут первыми,
     * неизвестные колонки — последними.
     */
    private static int columnRank(String column) {
        if (column == null) {
            return -1;
        }
        int rank = CsvColumns.NAMES.indexOf(column);
        return rank == -1 ? CsvColumns.NAMES.size() : rank;
    }
}
