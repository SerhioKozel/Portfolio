package by.strimka.web.service;

import by.strimka.domain.PeriodRecord;
import by.strimka.storage.MetricPeriodRepository;
import by.strimka.storage.TeamRepository;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Импорт CSV: расчёт отчёта и сохранение принятых команд и периодов в одной транзакции.
 */
@Service
public class ReportImportService {

    private final ReportService reportService;
    private final TeamRepository teamRepository;
    private final MetricPeriodRepository periodRepository;

    /**
     * Создаёт сервис импорта поверх расчёта и репозиториев PostgreSQL.
     */
    public ReportImportService(ReportService reportService, TeamRepository teamRepository,
                               MetricPeriodRepository periodRepository) {
        this.reportService = reportService;
        this.teamRepository = teamRepository;
        this.periodRepository = periodRepository;
    }

    /**
     * Считает отчёт и сохраняет записи, прошедшие проверку. Повторная загрузка обновляет
     * команду и период по ключу «команда + месяц». Отклонённый файл и ошибка расчёта
     * не пишут в базу.
     */
    @Transactional
    public Calculation importReport(InputStream csv) {
        Calculation calculation = reportService.calculate(csv);
        Map<String, Long> teamIds = new HashMap<>();
        for (PeriodRecord record : calculation.records()) {
            Long teamId = teamIds.get(record.teamName());
            if (teamId == null) {
                teamId = teamRepository.upsert(record.teamName(), record.purpose(), record.criticality());
                teamIds.put(record.teamName(), teamId);
            }
            periodRepository.upsert(teamId, record);
        }
        return calculation;
    }
}
