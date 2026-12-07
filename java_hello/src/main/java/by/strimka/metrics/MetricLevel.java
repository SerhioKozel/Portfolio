package by.strimka.metrics;

/**
 * Уровень выполнения метрики. PRO и OTHER — уровни DORA, PASSED — уровень метрики качества,
 * FAILED — невыполнение. UNDEFINED — значение не определено (деление на ноль при ненулевом числителе),
 * метрика не выполнена и не провалена, а не рассчитана. Выполненными считаются PRO, OTHER и PASSED.
 */
public enum MetricLevel {
    PRO,
    OTHER,
    PASSED,
    FAILED,
    UNDEFINED
}
