package by.strimka.web.view;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import by.strimka.domain.Criticality;
import by.strimka.report.MetricReport;
import by.strimka.report.MonthReport;
import by.strimka.report.TeamReport;
import by.strimka.storage.TeamRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class TeamPageViewTest {

    @Test
    @DisplayName("Баллы месяцев показываются без хвостовых нулей, пустой балл заменяется прочерком")
    void percentText_formatsValues() {
        assertTimeout(HANG_GUARD, () -> {
            TeamPageView view = TeamPageView.of(1, report(
                    month(2026, 9, "100.00"),
                    month(2026, 10, "87.50"),
                    month(2026, 11, null)));

            assertEquals("100", view.percentText(view.months().get(0)));
            assertEquals("87.5", view.percentText(view.months().get(1)));
            assertEquals("—", view.percentText(view.months().get(2)));
            assertEquals(2026, view.latestMonth().year());
            assertEquals(11, view.latestMonth().month());
        });
    }

    @Test
    @DisplayName("Команда без периодов не имеет последнего месяца и баллов")
    void empty_hasNoMonths() {
        assertTimeout(HANG_GUARD, () -> {
            TeamPageView view = TeamPageView.empty(new TeamRecord(
                    7, "Empty", "Назначение", Criticality.BEST_EFFORTS, Instant.EPOCH, Instant.EPOCH));

            assertEquals(List.of(), view.months());
            assertNull(view.latestMonth());
            assertNull(view.verdict());
        });
    }

    private static MonthReport month(int year, int month, String percent) {
        BigDecimal value = percent == null ? null : new BigDecimal(percent);
        return new MonthReport(year, month, value,
                new MonthReport.Components(
                        new MonthReport.Balance(1, 0),
                        new MonthReport.Balance(1, 0),
                        new MonthReport.Total(1, 1)),
                List.of(new MetricReport("MTTR", "DORA", 1, "PASSED", BigDecimal.ONE)));
    }

    private static TeamReport report(MonthReport... months) {
        return new TeamReport(
                new TeamReport.Team("Payments", "Назначение", "BestEfforts"),
                new TeamReport.Result(List.of(months), 0, "PASSED"));
    }
}
