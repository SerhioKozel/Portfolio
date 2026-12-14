package by.strimka.web.view;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.domain.Criticality;
import by.strimka.report.MetricReport;
import by.strimka.report.MonthReport;
import by.strimka.report.QualityReport;
import by.strimka.report.TeamReport;
import by.strimka.storage.TeamRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class DashboardViewTest {

    @Test
    @DisplayName("Пустые данные дают пустое состояние без KPI")
    void of_emptyDataHasEmptyState() {
        assertTimeout(HANG_GUARD, () -> {
            DashboardView view = DashboardView.of(new QualityReport(List.of()), List.of());

            assertTrue(view.empty());
            assertEquals(0, view.teamCount());
            assertEquals(0, view.measuredTeams());
            assertEquals(0, view.months());
            assertNull(view.averagePercent());
            assertEquals(new DashboardView.VerdictCounts(0, 0, 0), view.verdicts());
            assertTrue(view.teams().isEmpty());
            assertTrue(view.trends().isEmpty());
            assertTrue(view.levels().isEmpty());
            assertTrue(view.categories().isEmpty());
        });
    }

    @Test
    @DisplayName("Несколько команд дают KPI, динамику и строки списка")
    void of_severalTeamsAggregatesScores() {
        assertTimeout(HANG_GUARD, () -> {
            List<TeamRecord> teams = List.of(
                    team(1, "Alpha"), team(2, "Beta"), team(3, "Gamma"), team(4, "Delta"));
            QualityReport report = new QualityReport(List.of(
                    teamReport("Alpha", "PASSED",
                            month(2026, 9, "100.00", "PRO", "QUALITY"),
                            month(2026, 10, "50.00", "OTHER")),
                    teamReport("Beta", "FAILED", month(2026, 9, "20.00", "FAILED")),
                    teamReport("Gamma", "NOT_EVALUATED", month(2026, 10, null, "UNDEFINED"))));

            DashboardView view = DashboardView.of(report, teams);

            assertFalse(view.empty());
            assertEquals(4, view.teamCount());
            assertEquals(3, view.measuredTeams());
            assertEquals(4, view.months());
            assertEquals(new BigDecimal("56.67"), view.averagePercent());
            assertEquals(new DashboardView.VerdictCounts(1, 1, 1), view.verdicts());

            assertEquals(2, view.trends().size());
            assertEquals(new DashboardView.TrendPoint(2026, 9, new BigDecimal("60.00"), 2),
                    view.trends().get(0));
            assertEquals(new DashboardView.TrendPoint(2026, 10, new BigDecimal("50.00"), 1),
                    view.trends().get(1));

            assertEquals(List.of(
                    new DashboardView.LevelShare("PRO", 1),
                    new DashboardView.LevelShare("OTHER", 1),
                    new DashboardView.LevelShare("FAILED", 1),
                    new DashboardView.LevelShare("UNDEFINED", 1)), view.levels());
            assertEquals(List.of(
                    new DashboardView.CategoryShare("QUALITY", 1),
                    new DashboardView.CategoryShare("DORA", 3)), view.categories());

            DashboardView.TeamRow alpha = view.teams().get(0);
            assertEquals("Alpha", alpha.name());
            assertEquals("PASSED", alpha.verdict());
            assertEquals(new BigDecimal("75.00"), alpha.averagePercent());
            assertEquals(2, alpha.months());
            assertEquals("2026-10", alpha.lastPeriod());
            assertEquals(new BigDecimal("20.00"), view.teams().get(1).averagePercent());
            assertNull(view.teams().get(2).averagePercent());
            assertEquals("NOT_EVALUATED", view.teams().get(2).verdict());
            assertNull(view.teams().get(3).verdict());
            assertEquals(0, view.teams().get(3).months());
            assertNull(view.teams().get(3).lastPeriod());

            assertEquals("56.67", view.averagePercentText());
            assertEquals("75", alpha.averagePercentText());
            assertEquals("20", view.teams().get(1).averagePercentText());
            assertEquals("—", view.teams().get(2).averagePercentText());
            assertEquals("2026-09", view.trends().getFirst().periodText());
            assertEquals("50", view.trends().get(1).averagePercentText());
        });
    }

    @Test
    @DisplayName("Команда без периодов остаётся в списке с пометкой нет данных")
    void of_teamWithoutPeriodsHasNoVerdict() {
        assertTimeout(HANG_GUARD, () -> {
            DashboardView view = DashboardView.of(new QualityReport(List.of()),
                    List.of(team(7, "Empty")));

            assertFalse(view.empty());
            assertEquals(1, view.teamCount());
            assertEquals(0, view.measuredTeams());
            assertEquals(0, view.months());
            assertNull(view.averagePercent());
            assertEquals(1, view.teams().size());
            assertNull(view.teams().getFirst().verdict());
            assertEquals("Empty", view.teams().getFirst().name());
            assertEquals("BestEfforts", view.teams().getFirst().criticality());
        });
    }

    private static MonthReport month(int year, int month, String percent, String level) {
        return month(year, month, percent, level, "DORA");
    }

    private static MonthReport month(int year, int month, String percent, String level, String category) {
        BigDecimal value = percent == null ? null : new BigDecimal(percent);
        MetricReport metric = new MetricReport("MTTR", category, 1, level, BigDecimal.ONE);
        return new MonthReport(year, month, value,
                new MonthReport.Components(
                        new MonthReport.Balance(1, 0),
                        new MonthReport.Balance(1, 0),
                        new MonthReport.Total(1, 1)),
                List.of(metric));
    }

    private static TeamReport teamReport(String name, String verdict, MonthReport... months) {
        return new TeamReport(
                new TeamReport.Team(name, "Назначение", "BestEfforts"),
                new TeamReport.Result(List.of(months), 0, verdict));
    }

    private static TeamRecord team(long id, String name) {
        return new TeamRecord(id, name, "Назначение", Criticality.BEST_EFFORTS,
                Instant.EPOCH, Instant.EPOCH);
    }
}
