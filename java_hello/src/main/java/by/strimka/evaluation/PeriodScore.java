package by.strimka.evaluation;

import by.strimka.metrics.Category;
import by.strimka.metrics.Metric;
import by.strimka.metrics.MetricCatalog;
import by.strimka.metrics.MetricLevel;
import java.util.List;

/**
 * Результат одного месяца команды. Компоненты А, Б, С, Д, Е, Ж хранятся явно,
 * чтобы формулу ИТОГ можно было проверить без повторного разбора входа.
 */
public record PeriodScore(
        int year,
        int month,
        List<Metric> metrics,
        int doraPassed,
        int qualityPassed,
        int doraFailed,
        int qualityFailed,
        int doraTotal,
        int qualityTotal,
        double percent) {

    // Compact-конструктор: копия списка защищает от изменения извне.

    /**
     * Копирует список метрик, чтобы результат месяца не менялся извне.
     */
    public PeriodScore {
        metrics = List.copyOf(metrics);
    }

    /**
     * Месяц рассчитан, если все метрики определены. Иначе ИТОГ не считается (NaN), а месяц не рассчитан.
     */
    public boolean determined() {
        return !Double.isNaN(percent);
    }

    /**
     * Суммирует веса выполненных и невыполненных метрик по категориям.
     * Неопределённая метрика не входит ни в выполненные, ни в невыполненные, а ИТОГ месяца становится NaN.
     */
    public static PeriodScore of(int year, int month, List<Metric> metrics) {
        int doraPassed = 0;
        int qualityPassed = 0;
        int doraFailed = 0;
        int qualityFailed = 0;
        boolean undetermined = false;

        for (Metric metric : metrics) {
            if (metric.level() == MetricLevel.UNDEFINED) {
                undetermined = true;
                continue;
            }
            if (metric.category() == Category.DORA) {
                if (metric.passed()) {
                    doraPassed += metric.weight();
                } else {
                    doraFailed += metric.weight();
                }
            } else {
                if (metric.passed()) {
                    qualityPassed += metric.weight();
                } else {
                    qualityFailed += metric.weight();
                }
            }
        }

        int doraTotal = MetricCatalog.totalWeight(Category.DORA);
        int qualityTotal = MetricCatalog.totalWeight(Category.QUALITY);
        // Формула ИТОГ из задания: (выполнено − не выполнено) / суммарный вес × 100.
        // Результат может быть отрицательным, если невыполнено больше половины веса.
        double percent = undetermined
                ? Double.NaN
                : (doraPassed + qualityPassed - doraFailed - qualityFailed) * 100.0 / (doraTotal + qualityTotal);

        return new PeriodScore(year, month, metrics, doraPassed, qualityPassed,
                doraFailed, qualityFailed, doraTotal, qualityTotal, percent);
    }
}
