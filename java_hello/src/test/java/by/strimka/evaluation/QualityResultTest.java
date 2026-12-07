package by.strimka.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.metrics.Metric;
import by.strimka.metrics.MetricCatalog;
import by.strimka.metrics.MetricCode;
import by.strimka.metrics.MetricLevel;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
@Epic("Калькулятор качества")
@Feature("Расчёт вердикта")
class QualityResultTest {

    private static final List<MetricCode> DORA = List.of(
            MetricCode.CHANGES_LEAD_TIME, MetricCode.CHANGE_FAILURE_RATE,
            MetricCode.DEPLOYMENT_RATE, MetricCode.MTTR);
    private static final List<MetricCode> QUALITY = List.of(
            MetricCode.PROD_BUGS_SHARE, MetricCode.TEST_BUGS_SHARE,
            MetricCode.PROD_BUGS_LEAK, MetricCode.TESTING_CYCLE_TIME);

    /**
     * Месяц: doraPassed DORA-метрик выполнены (PRO), qualityPassed quality-метрик выполнены.
     */
    private static PeriodScore month(int month, int doraPassed, int qualityPassed) {
        List<Metric> metrics = new ArrayList<>();
        for (int i = 0; i < DORA.size(); i++) {
            metrics.add(result(DORA.get(i), i < doraPassed ? MetricLevel.PRO : MetricLevel.FAILED));
        }
        for (int i = 0; i < QUALITY.size(); i++) {
            metrics.add(result(QUALITY.get(i), i < qualityPassed ? MetricLevel.PASSED : MetricLevel.FAILED));
        }
        return PeriodScore.of(2026, month, metrics);
    }

    private static Metric result(MetricCode code, MetricLevel level) {
        MetricCatalog.Definition definition = MetricCatalog.get(code);
        return new Metric(code, definition.category(), definition.weight(), level, 0.0);
    }

    private static PeriodScore good(int month) {
        return month(month, 4, 4);
    }

    /**
     * ИТОГ = 50 % ровно: (8 + 1 − 3) / 12 × 100.
     */
    private static PeriodScore exactlyFifty(int month) {
        return month(month, 4, 1);
    }

    private static PeriodScore low(int month) {
        return month(month, 0, 0);
    }

    /**
     * Месяц с одной неопределённой квалити-метрикой (например, closedTasks = 0 при ненулевых багах).
     */
    private static PeriodScore undefinedMonth(int month) {
        List<Metric> metrics = new ArrayList<>();
        for (MetricCode code : DORA) {
            metrics.add(result(code, MetricLevel.PRO));
        }
        metrics.add(result(QUALITY.get(0), MetricLevel.UNDEFINED));
        for (int i = 1; i < QUALITY.size(); i++) {
            metrics.add(result(QUALITY.get(i), MetricLevel.PASSED));
        }
        return PeriodScore.of(2026, month, metrics);
    }

    private static QualityResult verdict(PeriodScore... months) {
        return QualityResult.of(List.of(months));
    }

    @Test
    @DisplayName("Все 8 метрик выполнены дают ИТОГ 100 %")
    void percent_isHundred_whenAllMetricsPassed() {
        Allure.step("Act: все 8 метрик выполнены дают ИТОГ 100 %", step -> {
            double percent = good(9).percent();
            Allure.step("Assert: иТОГ 100 %", s -> {
                assertEquals(100.0, percent, 1e-9);
            });
        });
    }

    @Test
    @DisplayName("Баланс, дающий ровно 50 %, дает ИТОГ 50 %")
    void percent_isFifty_exactly_whenBalanceIsHalf() {
        Allure.step("Act: баланс, дающий ровно 50 %, дает ИТОГ 50 %", step -> {
            double percent = exactlyFifty(9).percent();
            Allure.step("Assert: иТОГ 50 %", s -> {
                assertEquals(50.0, percent, 1e-9);
            });
        });
    }

    @Test
    @DisplayName("Все метрики провалены дают ИТОГ −100 % без ограничения снизу")
    void percent_isMinusHundred_whenAllMetricsFailed() {
        Allure.step("Act: все метрики провалены дают ИТОГ −100 % без ограничения снизу", step -> {
            double percent = low(9).percent();
            Allure.step("Assert: иТОГ −100 %", s -> {
                assertEquals(-100.0, percent, 1e-9);
            });
        });
    }

    @Test
    @DisplayName("Три месяца ниже 50 % из четырёх делают команду невыполнившей требования")
    void team_failed_whenThreeMonthsBelowFifty() {
        Allure.step("Act: три месяца ниже 50 % из четырёх делают команду невыполнившей требования", step -> {
            QualityResult verdict = verdict(low(9), low(10), low(11), good(12));
            Allure.step("Assert: команда не выполнила требования", s -> {
                assertFalse(verdict.passed());
            });
            Allure.step("Assert: месяцев ниже 50 %: 3", s -> {
                assertEquals(3, verdict.monthsBelowFifty());
            });
        });
    }

    @Test
    @DisplayName("Два месяца ниже 50 % еще допустимы")
    void team_passed_whenTwoMonthsBelowFifty() {
        Allure.step("Act: два месяца ниже 50 % еще допустимы", step -> {
            QualityResult verdict = verdict(low(9), low(10), good(11), good(12));
            Allure.step("Assert: команда выполнила требования", s -> {
                assertTrue(verdict.passed());
            });
            Allure.step("Assert: месяцев ниже 50 %: 2", s -> {
                assertEquals(2, verdict.monthsBelowFifty());
            });
        });
    }

    @Test
    @DisplayName("Все месяцы выше 50 % дают выполнение требований")
    void team_passed_whenNoMonthBelowFifty() {
        Allure.step("Act: все месяцы выше 50 % дают выполнение требований", step -> {
            QualityResult verdict = verdict(good(9), good(10));
            Allure.step("Assert: команда выполнила требования", s -> {
                assertTrue(verdict.passed());
            });
            Allure.step("Assert: месяцев ниже 50 %: 0", s -> {
                assertEquals(0, verdict.monthsBelowFifty());
            });
        });
    }

    @Test
    @DisplayName("Три месяца ровно на 50 % не считаются ниже 50 %")
    void month_exactlyFifty_isNotCountedAsBelow() {
        Allure.step("Act: три месяца ровно на 50 % не считаются ниже 50 %", step -> {
            QualityResult verdict = verdict(exactlyFifty(9), exactlyFifty(10), exactlyFifty(11));
            Allure.step("Assert: месяцев ниже 50 %: 0", s -> {
                assertEquals(0, verdict.monthsBelowFifty());
            });
            Allure.step("Assert: команда выполнила требования", s -> {
                assertTrue(verdict.passed());
            });
        });
    }

    @Test
    @DisplayName("Месяц с неопределённой метрикой: вердикт «данных недостаточно», даже если остальные месяцы хороши")
    void verdict_isNotEvaluated_whenMonthIsUndetermined() {
        Allure.step("Act: один месяц не определён, остальные выполнены", step -> {
            PeriodScore undetermined = undefinedMonth(10);
            QualityResult result = verdict(good(9), undetermined, good(11));
            Allure.step("Assert: месяц не рассчитан, вердикт NOT_EVALUATED, passed() = false", s -> {
                assertFalse(undetermined.determined());
                assertEquals(QualityResult.Verdict.NOT_EVALUATED, result.verdict());
                assertFalse(result.passed());
            });
        });
    }

    @Test
    @DisplayName("Веса выполненных метрик суммируются отдельно по DORA и качеству")
    void of_sumsWeightsByCategory() {
        Allure.step("Act: две DORA и две quality метрики выполнены", step -> {
            PeriodScore score = PeriodScore.of(2026, 9, List.of(
                    result(MetricCode.CHANGES_LEAD_TIME, MetricLevel.PRO),
                    result(MetricCode.MTTR, MetricLevel.PRO),
                    result(MetricCode.PROD_BUGS_SHARE, MetricLevel.PASSED),
                    result(MetricCode.TEST_BUGS_SHARE, MetricLevel.PASSED)));
            Allure.step("Assert: DORA 4 из 8, качество 2 из 4", s -> {
                assertEquals(4, score.doraPassed());
                assertEquals(2, score.qualityPassed());
                assertEquals(8, score.doraTotal());
                assertEquals(4, score.qualityTotal());
            });
        });
    }

    @Test
    @DisplayName("Списки месяцев и метрик защищены копией и не меняются через аксессоры")
    void results_useDefensiveCopies() {
        Allure.step("Act: исходные списки очищаются после создания результатов", step -> {
            List<PeriodScore> months = new ArrayList<>(List.of(good(9)));
            QualityResult result = QualityResult.of(months);
            List<Metric> metrics = new ArrayList<>(good(10).metrics());
            PeriodScore score = PeriodScore.of(2026, 11, metrics);
            months.clear();
            metrics.clear();
            Allure.step("Assert: копии полны, аксессоры не поддерживают изменение", s -> {
                assertEquals(1, result.months().size());
                assertEquals(8, score.metrics().size());
                assertThrows(UnsupportedOperationException.class, () -> result.months().clear());
                assertThrows(UnsupportedOperationException.class, () -> score.metrics().clear());
            });
        });
    }
}
