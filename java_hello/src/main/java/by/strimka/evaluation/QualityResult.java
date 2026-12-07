package by.strimka.evaluation;

import java.util.List;

/**
 * Итог по команде за все месяцы: месяцы, число месяцев ниже порога и вердикт.
 * Команда выполнила требования, если месяцев ниже порога не больше двух.
 * Если хотя бы один месяц не рассчитан, вердикт NOT_EVALUATED: данных недостаточно.
 */
public record QualityResult(List<PeriodScore> months, long monthsBelowFifty, Verdict verdict) {

    /**
     * Вердикт команды. NOT_EVALUATED имеет приоритет: при неполных данных нельзя ни признать,
     * ни отвергнуть выполнение требований.
     */
    public enum Verdict {
        PASSED,
        FAILED,
        NOT_EVALUATED
    }

    // Месяц ниже этого процента считается неудачным.
    private static final double THRESHOLD_PERCENT = 50.0;
    // Сколько неудачных месяцев допускается.
    private static final int ALLOWED_MONTHS_BELOW = 2;

    // Compact-конструктор: копия списка месяцев защищает от изменения извне.

    /**
     * Копирует список месяцев, чтобы результат команды не менялся извне.
     */
    public QualityResult {
        months = List.copyOf(months);
    }

    /**
     * Команда выполнила требования: вердикт PASSED. Для NOT_EVALUATED и FAILED возвращает false.
     */
    public boolean passed() {
        return verdict == Verdict.PASSED;
    }

    /**
     * Считает итог по команде: сколько месяцев ниже порога и какой вердикт.
     */
    public static QualityResult of(List<PeriodScore> months) {
        // Считаем строго ниже порога: месяц ровно на 50 % неудачным не считается.
        // Неопределённые месяцы в подсчёт не попадают.
        long below = months.stream()
                .filter(month -> month.determined() && month.percent() < THRESHOLD_PERCENT)
                .count();
        Verdict verdict;
        if (months.stream().anyMatch(month -> !month.determined())) {
            verdict = Verdict.NOT_EVALUATED;
        } else {
            verdict = below <= ALLOWED_MONTHS_BELOW ? Verdict.PASSED : Verdict.FAILED;
        }
        return new QualityResult(months, below, verdict);
    }
}
