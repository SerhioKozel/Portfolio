package by.strimka.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.domain.Criticality;
import by.strimka.domain.PeriodRecord;
import by.strimka.metrics.MetricCode;
import by.strimka.metrics.MetricLevel;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Чистые статические расчёты TeamEvaluator: без пула потоков и без файлов.
 */
@Tag("unit")
@Epic("Калькулятор качества")
@Feature("Расчёт вердикта")
class TeamEvaluatorTest {

    @Test
    @DisplayName("Месяцы команды сортируются по году и месяцу независимо от порядка входа")
    void evaluateTeam_sortsMonths() {
        QualityEntry entry = TeamEvaluator.evaluateTeam(List.of(record(11), record(9), record(10)));
        assertNotNull(entry);
        assertEquals(List.of(9, 10, 11),
                entry.result().months().stream().map(PeriodScore::month).toList());
    }

    @Test
    @DisplayName("Корректный месяц даёт восемь определённых метрик и рассчитанный ИТОГ")
    void evaluatePeriod_computesAllMetrics() {
        PeriodScore score = TeamEvaluator.evaluatePeriod(record(9));
        assertEquals(8, score.metrics().size());
        assertEquals(8, score.doraTotal());
        assertEquals(4, score.qualityTotal());
        assertFalse(score.metrics().stream().anyMatch(metric -> metric.level() == MetricLevel.UNDEFINED));
        assertTrue(score.determined());
    }

    @Test
    @DisplayName("Неопределённая DORA-метрика делает месяц нерассчитанным")
    void evaluatePeriod_marksUndefined_whenDoraValueIsNaN() {
        PeriodRecord undefinedFailureRate = new PeriodRecord(2026, 9, "Payments", "Платежи",
                Criticality.BEST_EFFORTS, 5, 100, 30, 200, 1000, 50, 0, 1, 30);
        PeriodScore score = TeamEvaluator.evaluatePeriod(undefinedFailureRate);
        assertFalse(score.determined());
        assertTrue(Double.isNaN(score.percent()));
        assertTrue(score.metrics().stream().anyMatch(metric -> metric.code() == MetricCode.CHANGE_FAILURE_RATE
                && metric.level() == MetricLevel.UNDEFINED));
    }

    // Корректная запись за указанный месяц: все метрики определены.
    private static PeriodRecord record(int month) {
        return new PeriodRecord(2026, month, "Payments", "Платежи", Criticality.BEST_EFFORTS,
                5, 100, 30, 200, 1000, 50, 40, 1, 30);
    }
}
