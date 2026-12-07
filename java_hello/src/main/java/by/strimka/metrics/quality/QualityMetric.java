package by.strimka.metrics.quality;

import by.strimka.metrics.MetricLevel;
import by.strimka.utils.Utils;

/**
 * Базовый класс метрик качества. Общий алгоритм (проверка знаменателя, процент, сравнение
 * с порогом) находится здесь. Наследники задают только числитель, знаменатель и порог.
 */
public abstract class QualityMetric {

    // Числитель и знаменатель в одних единицах, процент считает value().

    /**
     * Числитель. Единицы совпадают со знаменателем, процент считает {@link #value()}.
     */
    protected abstract double numerator();

    /**
     * Знаменатель. Ноль допустим: правило его обработки описано в {@link by.strimka.utils.Utils#ratioPercent}.
     */
    protected abstract double denominator();

    /**
     * Порог в процентах. Метрика выполнена, если значение строго меньше порога.
     */
    protected abstract double getSla();

    /**
     * Процент = числитель / знаменатель × 100. Может быть NaN, если значение не определено.
     */
    public final double value() {
        return Utils.ratioPercent(numerator(), denominator());
    }

    // Сравнение строгое: значение, равное порогу, не выполняет требование.
    // Пороги DORA задаются в калькуляторах dora/*, и их границы не всегда включительные.

    /**
     * Уровень метрики: PASSED, если значение строго меньше порога, иначе FAILED.
     * Неопределённое или non-finite значение даёт UNDEFINED.
     */
    public final MetricLevel level() {
        double value = value();
        if (!Double.isFinite(value)) {
            return MetricLevel.UNDEFINED;
        }
        return value < getSla() ? MetricLevel.PASSED : MetricLevel.FAILED;
    }
}
