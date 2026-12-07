package by.strimka.utils;

/**
 * Вспомогательные функции. Состояния нет, конструктор приватный.
 */
public final class Utils {

    private Utils() {
    }

    /**
     * Процент = numerator / denominator × 100. Единственный способ считать проценты в проекте.
     * Правило при нулевом знаменателе: 0 / 0 = 0 % (нет работы и нет проблем);
     * x / 0 при x > 0 = NaN, то есть значение не определено и месяц не рассчитывается.
     * Если результат не является конечным числом (например, переполнение), возвращается NaN.
     */
    public static double ratioPercent(double numerator, double denominator) {
        if (denominator == 0) {
            return numerator == 0 ? 0.0 : Double.NaN;
        }
        double result = numerator * 100.0 / denominator;
        return Double.isFinite(result) ? result : Double.NaN;
    }
}
