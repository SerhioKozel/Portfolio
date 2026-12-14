package by.strimka.validation;

/**
 * Общие ограничения входных метрик и команд. Используются и при разборе CSV,
 * и при проверке REST-запросов, чтобы правила не расходились.
 */
public final class MetricLimits {

    /** Минимальный месяц периода. */
    public static final int MIN_MONTH = 1;
    /** Максимальный месяц периода. */
    public static final int MAX_MONTH = 12;
    /** Минимальный год периода. */
    public static final int MIN_YEAR = 2020;
    /** Максимальный год периода. */
    public static final int MAX_YEAR = 2100;
    /** Верхняя граница числовых значений метрик. */
    public static final int MAX_NUMERIC_VALUE = 1_000_000;
    /** Максимальная длина названия команды. */
    public static final int MAX_TEAM_NAME = 200;
    /** Максимальная длина назначения команды. */
    public static final int MAX_PURPOSE = 500;

    private MetricLimits() {
    }
}
