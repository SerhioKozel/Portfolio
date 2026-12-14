package by.strimka.storage;

import by.strimka.domain.PeriodRecord;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице метрик по месяцам. Период уникален в пределах команды.
 */
@Repository
public class MetricPeriodRepository {

    private static final String COLUMNS =
            "SELECT id, team_id, year, month, prod_bugs, closed_tasks, test_bugs, testing_time, "
                    + "lead_time, changes_lead_time, releases, failures, mttr, created_at, updated_at "
                    + "FROM metric_periods";
    private static final String FIND_BY_TEAM = COLUMNS + " WHERE team_id = ? ORDER BY year, month";
    private static final String FIND_BY_TEAM_AND_PERIOD =
            COLUMNS + " WHERE team_id = ? AND year = ? AND month = ?";
    private static final String INSERT =
            "INSERT INTO metric_periods (team_id, year, month, prod_bugs, closed_tasks, test_bugs, "
                    + "testing_time, lead_time, changes_lead_time, releases, failures, mttr) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";
    private static final String UPSERT =
            "INSERT INTO metric_periods (team_id, year, month, prod_bugs, closed_tasks, test_bugs, "
                    + "testing_time, lead_time, changes_lead_time, releases, failures, mttr) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                    + "ON CONFLICT (team_id, year, month) DO UPDATE SET "
                    + "prod_bugs = EXCLUDED.prod_bugs, closed_tasks = EXCLUDED.closed_tasks, "
                    + "test_bugs = EXCLUDED.test_bugs, testing_time = EXCLUDED.testing_time, "
                    + "lead_time = EXCLUDED.lead_time, changes_lead_time = EXCLUDED.changes_lead_time, "
                    + "releases = EXCLUDED.releases, failures = EXCLUDED.failures, "
                    + "mttr = EXCLUDED.mttr, updated_at = CURRENT_TIMESTAMP";
    private static final String UPDATE =
            "UPDATE metric_periods SET prod_bugs = ?, closed_tasks = ?, test_bugs = ?, "
                    + "testing_time = ?, lead_time = ?, changes_lead_time = ?, releases = ?, "
                    + "failures = ?, mttr = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE team_id = ? AND year = ? AND month = ?";
    private static final String DELETE =
            "DELETE FROM metric_periods WHERE team_id = ? AND year = ? AND month = ?";

    private final JdbcTemplate jdbc;

    /**
     * Создаёт репозиторий поверх источника данных PostgreSQL.
     */
    public MetricPeriodRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Возвращает периоды команды в порядке месяцев.
     */
    public List<MetricPeriodRecord> findByTeamId(long teamId) {
        return jdbc.query(FIND_BY_TEAM, MetricPeriodRepository::mapRow, teamId);
    }

    /**
     * Ищет период команды.
     */
    public Optional<MetricPeriodRecord> findByTeamIdAndPeriod(long teamId, int year, int month) {
        return jdbc.query(FIND_BY_TEAM_AND_PERIOD, MetricPeriodRepository::mapRow, teamId, year, month)
                .stream()
                .findFirst();
    }

    /**
     * Добавляет период и возвращает его идентификатор. Дубликат ключа «команда + год + месяц»
     * нарушает уникальный индекс PostgreSQL.
     */
    public long insert(long teamId, PeriodRecord record) {
        Long id = jdbc.queryForObject(INSERT, Long.class,
                teamId,
                record.year(),
                record.month(),
                record.prodBugs(),
                record.closedTasks(),
                record.testBugs(),
                record.testingTime(),
                record.leadTime(),
                record.changesLeadTime(),
                record.releases(),
                record.failures(),
                record.mttr());
        if (id == null) {
            throw new IllegalStateException("PostgreSQL не вернул идентификатор периода");
        }
        return id;
    }

    /**
     * Вставляет период или обновляет его метрики при повторной загрузке.
     */
    public void upsert(long teamId, PeriodRecord record) {
        jdbc.update(UPSERT,
                teamId,
                record.year(),
                record.month(),
                record.prodBugs(),
                record.closedTasks(),
                record.testBugs(),
                record.testingTime(),
                record.leadTime(),
                record.changesLeadTime(),
                record.releases(),
                record.failures(),
                record.mttr());
    }

    /**
     * Заменяет метрики существующего периода. Возвращает {@code false}, если периода нет.
     */
    public boolean update(long teamId, PeriodRecord record) {
        return jdbc.update(UPDATE,
                record.prodBugs(),
                record.closedTasks(),
                record.testBugs(),
                record.testingTime(),
                record.leadTime(),
                record.changesLeadTime(),
                record.releases(),
                record.failures(),
                record.mttr(),
                teamId,
                record.year(),
                record.month()) > 0;
    }

    /**
     * Удаляет период. Возвращает {@code false}, если периода нет.
     */
    public boolean delete(long teamId, int year, int month) {
        return jdbc.update(DELETE, teamId, year, month) > 0;
    }

    private static MetricPeriodRecord mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new MetricPeriodRecord(
                resultSet.getLong("id"),
                resultSet.getLong("team_id"),
                resultSet.getInt("year"),
                resultSet.getInt("month"),
                resultSet.getInt("prod_bugs"),
                resultSet.getInt("closed_tasks"),
                resultSet.getInt("test_bugs"),
                resultSet.getDouble("testing_time"),
                resultSet.getDouble("lead_time"),
                resultSet.getDouble("changes_lead_time"),
                resultSet.getInt("releases"),
                resultSet.getInt("failures"),
                resultSet.getDouble("mttr"),
                resultSet.getObject("created_at", OffsetDateTime.class).toInstant(),
                resultSet.getObject("updated_at", OffsetDateTime.class).toInstant());
    }
}
