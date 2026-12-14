package by.strimka.storage;

import by.strimka.domain.Criticality;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице команд. Название уникально с учётом регистра, как во входном CSV.
 */
@Repository
public class TeamRepository {

    private static final String COLUMNS =
            "SELECT id, name, purpose, criticality, created_at, updated_at FROM teams";
    private static final String FIND_ALL = COLUMNS + " ORDER BY name";
    private static final String FIND_BY_ID = COLUMNS + " WHERE id = ?";
    private static final String FIND_BY_NAME = COLUMNS + " WHERE name = ?";
    private static final String INSERT =
            "INSERT INTO teams (name, purpose, criticality) VALUES (?, ?, ?) RETURNING id";
    private static final String UPDATE =
            "UPDATE teams SET name = ?, purpose = ?, criticality = ?, updated_at = CURRENT_TIMESTAMP "
                    + "WHERE id = ?";
    private static final String DELETE = "DELETE FROM teams WHERE id = ?";
    private static final String UPSERT =
            "INSERT INTO teams (name, purpose, criticality) VALUES (?, ?, ?) "
                    + "ON CONFLICT (name) DO UPDATE SET purpose = EXCLUDED.purpose, "
                    + "criticality = EXCLUDED.criticality, updated_at = CURRENT_TIMESTAMP RETURNING id";

    private final JdbcTemplate jdbc;

    /**
     * Создаёт репозиторий поверх источника данных PostgreSQL.
     */
    public TeamRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Возвращает все команды в порядке названия.
     */
    public List<TeamRecord> findAll() {
        return jdbc.query(FIND_ALL, TeamRepository::mapRow);
    }

    /**
     * Ищет команду по идентификатору.
     */
    public Optional<TeamRecord> findById(long id) {
        return jdbc.query(FIND_BY_ID, TeamRepository::mapRow, id).stream().findFirst();
    }

    /**
     * Ищет команду по точному названию.
     */
    public Optional<TeamRecord> findByName(String name) {
        return jdbc.query(FIND_BY_NAME, TeamRepository::mapRow, name).stream().findFirst();
    }

    /**
     * Добавляет команду и возвращает её идентификатор.
     */
    public long insert(String name, String purpose, Criticality criticality) {
        Long id = jdbc.queryForObject(INSERT, Long.class, name, purpose, criticality.name());
        if (id == null) {
            throw new IllegalStateException("PostgreSQL не вернул идентификатор команды");
        }
        return id;
    }

    /**
     * Обновляет команду. Возвращает {@code false}, если команды нет.
     */
    public boolean update(long id, String name, String purpose, Criticality criticality) {
        return jdbc.update(UPDATE, name, purpose, criticality.name(), id) > 0;
    }

    /**
     * Удаляет команду. Периоды удаляются каскадом. Возвращает {@code false}, если команды нет.
     */
    public boolean delete(long id) {
        return jdbc.update(DELETE, id) > 0;
    }

    /**
     * Вставляет команду или обновляет назначение и критичность при совпадении названия.
     * Возвращает идентификатор сохранённой команды.
     */
    public long upsert(String name, String purpose, Criticality criticality) {
        Long id = jdbc.queryForObject(UPSERT, Long.class, name, purpose, criticality.name());
        if (id == null) {
            throw new IllegalStateException("PostgreSQL не вернул идентификатор команды");
        }
        return id;
    }

    private static TeamRecord mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new TeamRecord(
                resultSet.getLong("id"),
                resultSet.getString("name"),
                resultSet.getString("purpose"),
                Criticality.valueOf(resultSet.getString("criticality")),
                resultSet.getObject("created_at", OffsetDateTime.class).toInstant(),
                resultSet.getObject("updated_at", OffsetDateTime.class).toInstant());
    }
}
