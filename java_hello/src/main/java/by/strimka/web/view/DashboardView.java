package by.strimka.web.view;

import by.strimka.report.MetricReport;
import by.strimka.report.MonthReport;
import by.strimka.report.QualityReport;
import by.strimka.report.TeamReport;
import by.strimka.storage.TeamRecord;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Данные дашборда: KPI, список команд, динамика по месяцам и распределение уровней.
 * Агрегаты считаются без обращения к базе, поэтому проверяются unit-тестами.
 *
 * @param empty в базе нет ни одной команды
 * @param teamCount общее число сохранённых команд
 * @param measuredTeams число команд, для которых построен отчёт (включая NOT_EVALUATED)
 * @param months общее число сохранённых месяцев
 * @param averagePercent средний балл по рассчитанным месяцам; {@code null}, если считать нечего
 * @param verdicts распределение вердиктов среди рассчитанных команд
 * @param teams строки списка команд
 * @param trends динамика среднего балла по месяцам
 * @param levels распределение уровней метрик
 * @param categories распределение метрик качества и DORA
 */
public record DashboardView(
        boolean empty,
        int teamCount,
        int measuredTeams,
        int months,
        BigDecimal averagePercent,
        VerdictCounts verdicts,
        List<TeamRow> teams,
        List<TrendPoint> trends,
        List<LevelShare> levels,
        List<CategoryShare> categories) {

    // Порядок уровней в распределении совпадает с доменным перечислением.
    private static final List<String> LEVEL_ORDER =
            List.of("PRO", "OTHER", "PASSED", "FAILED", "UNDEFINED");

    // Сначала метрики качества, затем DORA: так подписи графика идут слева направо.
    private static final List<String> CATEGORY_ORDER = List.of("QUALITY", "DORA");

    /**
     * Копирует списки, чтобы модель не менялась извне.
     */
    public DashboardView {
        teams = List.copyOf(teams);
        trends = List.copyOf(trends);
        levels = List.copyOf(levels);
        categories = List.copyOf(categories);
    }

    /**
     * Средний балл в едином формате: до двух знаков без хвостовых нулей или «—».
     */
    public String averagePercentText() {
        return formatPercent(averagePercent);
    }

    /**
     * Распределение вердиктов: сколько команд прошло, не прошло и не оценено.
     *
     * @param passed команды с вердиктом PASSED
     * @param failed команды с вердиктом FAILED
     * @param notEvaluated команды с вердиктом NOT_EVALUATED
     */
    public record VerdictCounts(int passed, int failed, int notEvaluated) {
    }

    /**
     * Строка списка команд на дашборде.
     *
     * @param id идентификатор команды
     * @param name название команды
     * @param purpose назначение команды
     * @param criticality критичность команды
     * @param verdict вердикт или {@code null}, если у команды нет периодов
     * @param averagePercent средний балл по месяцам команды или {@code null}
     * @param months число сохранённых месяцев
     * @param lastPeriod последний сохранённый месяц в виде {@code 2026-09} или {@code null}
     */
    public record TeamRow(
            long id,
            String name,
            String purpose,
            String criticality,
            String verdict,
            BigDecimal averagePercent,
            int months,
            String lastPeriod) {

        /**
         * Средний балл команды в едином формате или «—».
         */
        public String averagePercentText() {
            return formatPercent(averagePercent);
        }
    }

    /**
     * Точка динамики среднего балла за месяц.
     *
     * @param year год
     * @param month месяц
     * @param averagePercent средний балл по рассчитанным командам
     * @param measurements число рассчитанных месяцев в этом периоде
     */
    public record TrendPoint(int year, int month, BigDecimal averagePercent, int measurements) {

        /**
         * Период в виде {@code 2026-09} для сводки графика.
         */
        public String periodText() {
            return "%d-%02d".formatted(year, month);
        }

        /**
         * Средний балл периода в едином формате.
         */
        public String averagePercentText() {
            return formatPercent(averagePercent);
        }
    }

    /**
     * Доля метрик одного уровня.
     *
     * @param level уровень метрики
     * @param count число метрик с этим уровнем
     */
    public record LevelShare(String level, int count) {
    }

    /**
     * Число метрик одной категории.
     *
     * @param category категория метрики: QUALITY или DORA
     * @param count число метрик этой категории
     */
    public record CategoryShare(String category, int count) {
    }

    /**
     * Строит модель дашборда из рассчитанного отчёта и сохранённых команд.
     * Команды без периодов остаются в списке, но не входят в распределение вердиктов.
     */
    public static DashboardView of(QualityReport report, List<TeamRecord> teams) {
        Map<String, TeamReport> byName = new HashMap<>();
        for (TeamReport entry : report.entries()) {
            byName.put(entry.team().name(), entry);
        }

        int passed = 0;
        int failed = 0;
        int notEvaluated = 0;
        int monthCount = 0;
        Map<Long, TrendAccumulator> trendByMonth = new TreeMap<>();
        Map<String, Integer> levelCounts = new HashMap<>();
        Map<String, Integer> categoryCounts = new HashMap<>();
        List<BigDecimal> allPercents = new ArrayList<>();

        for (TeamReport entry : report.entries()) {
            switch (entry.result().verdict()) {
                case "PASSED" -> passed++;
                case "FAILED" -> failed++;
                case "NOT_EVALUATED" -> notEvaluated++;
                default -> {
                    // Неизвестный вердикт не участвует в KPI: его покажет строка команды.
                }
            }
            for (MonthReport month : entry.result().months()) {
                monthCount++;
                if (month.percent() != null) {
                    allPercents.add(month.percent());
                    long key = month.year() * 100L + month.month();
                    trendByMonth.computeIfAbsent(key, ignored -> new TrendAccumulator())
                            .add(month.percent());
                }
                for (MetricReport metric : month.metrics()) {
                    levelCounts.merge(metric.level(), 1, Integer::sum);
                    categoryCounts.merge(metric.category(), 1, Integer::sum);
                }
            }
        }

        List<TeamRow> rows = new ArrayList<>();
        int measuredTeams = 0;
        for (TeamRecord team : teams) {
            TeamReport entry = byName.get(team.name());
            if (entry == null) {
                rows.add(new TeamRow(team.id(), team.name(), team.purpose(),
                        team.criticality().csvValue(), null, null, 0, null));
                continue;
            }
            measuredTeams++;
            List<MonthReport> teamMonths = entry.result().months();
            rows.add(new TeamRow(team.id(), team.name(), team.purpose(),
                    team.criticality().csvValue(), entry.result().verdict(),
                    mean(teamMonths.stream().map(MonthReport::percent).toList()),
                    teamMonths.size(), lastPeriod(teamMonths)));
        }

        List<TrendPoint> trends = new ArrayList<>();
        for (Map.Entry<Long, TrendAccumulator> entry : trendByMonth.entrySet()) {
            TrendAccumulator value = entry.getValue();
            long key = entry.getKey();
            trends.add(new TrendPoint((int) (key / 100), (int) (key % 100),
                    value.mean(), value.count));
        }

        List<LevelShare> levels = new ArrayList<>();
        for (String level : LEVEL_ORDER) {
            Integer count = levelCounts.get(level);
            if (count != null) {
                levels.add(new LevelShare(level, count));
            }
        }

        List<CategoryShare> categories = new ArrayList<>();
        for (String category : CATEGORY_ORDER) {
            Integer count = categoryCounts.get(category);
            if (count != null) {
                categories.add(new CategoryShare(category, count));
            }
        }

        return new DashboardView(teams.isEmpty(), teams.size(), measuredTeams, monthCount,
                mean(allPercents), new VerdictCounts(passed, failed, notEvaluated),
                rows, trends, levels, categories);
    }

    private static String formatPercent(BigDecimal value) {
        return value == null ? "—" : value.stripTrailingZeros().toPlainString();
    }

    private static BigDecimal mean(List<BigDecimal> values) {
        List<BigDecimal> defined = values.stream().filter(value -> value != null).toList();
        if (defined.isEmpty()) {
            return null;
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal value : defined) {
            sum = sum.add(value);
        }
        return sum.divide(BigDecimal.valueOf(defined.size()), 2, RoundingMode.HALF_UP);
    }

    private static String lastPeriod(List<MonthReport> months) {
        return months.stream()
                .max(Comparator.comparingInt(MonthReport::year).thenComparingInt(MonthReport::month))
                .map(month -> "%d-%02d".formatted(month.year(), month.month()))
                .orElse(null);
    }

    // Накопитель для среднего балла по одному месяцу.
    private static final class TrendAccumulator {

        private double sum;
        private int count;

        private void add(BigDecimal percent) {
            sum += percent.doubleValue();
            count++;
        }

        private BigDecimal mean() {
            return BigDecimal.valueOf(sum / count).setScale(2, RoundingMode.HALF_UP);
        }
    }
}
