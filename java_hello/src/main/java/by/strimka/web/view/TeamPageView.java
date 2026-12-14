package by.strimka.web.view;

import by.strimka.report.MonthReport;
import by.strimka.report.TeamReport;
import by.strimka.storage.TeamRecord;
import java.math.BigDecimal;
import java.util.List;

/**
 * Данные страницы команды: сведения, месяцы и итог. Для команды без периодов
 * список месяцев пуст, а вердикт равен {@code null}.
 *
 * @param id идентификатор команды
 * @param name название команды
 * @param purpose назначение команды
 * @param criticality критичность команды
 * @param months рассчитанные месяцы в порядке возрастания
 * @param monthsBelowFifty число месяцев ниже порога
 * @param verdict вердикт или {@code null}, если периодов нет
 */
public record TeamPageView(
        long id,
        String name,
        String purpose,
        String criticality,
        List<MonthReport> months,
        long monthsBelowFifty,
        String verdict) {

    /**
     * Копирует список месяцев, чтобы модель не менялась извне.
     */
    public TeamPageView {
        months = List.copyOf(months);
    }

    /**
     * Последний месяц команды или {@code null}, если периодов нет.
     */
    public MonthReport latestMonth() {
        return months.isEmpty() ? null : months.getLast();
    }

    /**
     * Балл месяца в едином формате: до двух знаков без хвостовых нулей или «—».
     */
    public String percentText(MonthReport month) {
        BigDecimal percent = month.percent();
        return percent == null ? "—" : percent.stripTrailingZeros().toPlainString();
    }

    /**
     * Создаёт страницу по рассчитанному отчёту команды.
     */
    public static TeamPageView of(long id, TeamReport report) {
        return new TeamPageView(id, report.team().name(), report.team().purpose(),
                report.team().criticality(), report.result().months(),
                report.result().monthsBelowFifty(), report.result().verdict());
    }

    /**
     * Создаёт страницу команды, у которой ещё нет сохранённых периодов.
     */
    public static TeamPageView empty(TeamRecord team) {
        return new TeamPageView(team.id(), team.name(), team.purpose(),
                team.criticality().csvValue(), List.of(), 0, null);
    }
}
