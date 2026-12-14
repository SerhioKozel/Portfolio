package by.strimka.web.service;

import by.strimka.domain.PeriodRecord;
import by.strimka.report.QualityReport;
import by.strimka.report.ReportCalculator;
import by.strimka.report.ReportMapper;
import by.strimka.storage.MetricPeriodRecord;
import by.strimka.storage.MetricPeriodRepository;
import by.strimka.storage.TeamRecord;
import by.strimka.storage.TeamRepository;
import by.strimka.web.view.DashboardView;
import by.strimka.web.view.TeamPageView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Дашборд и страница команды по сохранённым данным. Записи из PostgreSQL превращаются
 * в {@link PeriodRecord} и считаются тем же {@link ReportCalculator}, что CLI и REST.
 */
@Service
public class DashboardService {

    private final TeamRepository teamRepository;
    private final MetricPeriodRepository periodRepository;
    private final ReportCalculator calculator;

    /**
     * Создаёт сервис дашборда поверх репозиториев и общего расчёта.
     */
    public DashboardService(TeamRepository teamRepository, MetricPeriodRepository periodRepository,
                            ReportCalculator calculator) {
        this.teamRepository = teamRepository;
        this.periodRepository = periodRepository;
        this.calculator = calculator;
    }

    /**
     * Собирает KPI, динамику и список команд из сохранённых периодов.
     */
    @Transactional(readOnly = true)
    public DashboardView load() {
        List<TeamRecord> teams = teamRepository.findAll();
        List<PeriodRecord> records = new ArrayList<>();
        for (TeamRecord team : teams) {
            records.addAll(periodsOf(team));
        }
        QualityReport report = records.isEmpty()
                ? new QualityReport(List.of())
                : ReportMapper.toReport(calculator.calculate(records));
        return DashboardView.of(report, teams);
    }

    /**
     * Возвращает страницу сохранённой команды. Пустой результат означает, что команды нет.
     * Команда без периодов возвращается с пустым списком месяцев, а не ошибкой.
     */
    @Transactional(readOnly = true)
    public Optional<TeamPageView> findTeam(long id) {
        return teamRepository.findById(id).map(team -> {
            List<PeriodRecord> records = periodsOf(team);
            if (records.isEmpty()) {
                return TeamPageView.empty(team);
            }
            QualityReport report = ReportMapper.toReport(calculator.calculate(records));
            return TeamPageView.of(team.id(), report.entries().getFirst());
        });
    }

    private List<PeriodRecord> periodsOf(TeamRecord team) {
        List<PeriodRecord> records = new ArrayList<>();
        for (MetricPeriodRecord period : periodRepository.findByTeamId(team.id())) {
            records.add(new PeriodRecord(period.year(), period.month(), team.name(), team.purpose(),
                    team.criticality(), period.prodBugs(), period.closedTasks(), period.testBugs(),
                    period.testingTime(), period.leadTime(), period.changesLeadTime(),
                    period.releases(), period.failures(), period.mttr()));
        }
        return records;
    }
}
