package by.strimka.storage;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице API-токенов. Имя токена уникально в пределах владельца, хеш — глобально.
 * Активным считается токен без отзыва и с неистёкшим сроком действия.
 */
@Repository
public class ApiTokenRepository {

    private static final String COLUMNS =
            "SELECT id, user_id, name, token_hash, token_prefix, created_at, last_used_at, "
                    + "expires_at, revoked_at FROM api_tokens";
    private static final String FIND_BY_USER =
            COLUMNS + " WHERE user_id = ? ORDER BY created_at DESC, id DESC";
    private static final String FIND_ACTIVE_BY_HASH =
            COLUMNS + " WHERE token_hash = ? AND revoked_at IS NULL AND expires_at > ?";
    private static final String FIND_BY_ID_AND_USER = COLUMNS + " WHERE id = ? AND user_id = ?";
    private static final String INSERT =
            "INSERT INTO api_tokens (user_id, name, token_hash, token_prefix, expires_at) "
                    + "VALUES (?, ?, ?, ?, ?) RETURNING id";
    private static final String REVOKE =
            "UPDATE api_tokens SET revoked_at = COALESCE(revoked_at, ?) "
                    + "WHERE id = ? AND user_id = ?";
    private static final String TOUCH_LAST_USED =
            "UPDATE api_tokens SET last_used_at = ? WHERE id = ? "
                    + "AND (last_used_at IS NULL OR last_used_at < ?)";

    private final JdbcTemplate jdbc;

    /**
     * Создаёт репозиторий поверх источника данных PostgreSQL.
     */
    public ApiTokenRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Возвращает токены владельца в порядке выпуска, начиная с последнего.
     */
    public List<ApiTokenRecord> findByUserId(long userId) {
        return jdbc.query(FIND_BY_USER, ApiTokenRepository::mapRow, userId);
    }

    /**
     * Ищет токен по идентификатору и владельцу. Чужой токен не находится.
     */
    public Optional<ApiTokenRecord> findByIdAndUserId(long id, long userId) {
        return jdbc.query(FIND_BY_ID_AND_USER, ApiTokenRepository::mapRow, id, userId)
                .stream()
                .findFirst();
    }

    /**
     * Ищет активный токен по хешу: без отзыва и с неистёкшим сроком на момент {@code moment}.
     */
    public Optional<ApiTokenRecord> findActiveByHash(String tokenHash, Instant moment) {
        return jdbc.query(FIND_ACTIVE_BY_HASH, ApiTokenRepository::mapRow,
                        tokenHash, timestamp(moment))
                .stream()
                .findFirst();
    }

    /**
     * Добавляет токен и возвращает его идентификатор. Повтор имени у владельца и повтор хеша
     * нарушают уникальные индексы PostgreSQL.
     */
    public long insert(long userId, String name, String tokenHash, String tokenPrefix,
            Instant expiresAt) {
        Long id = jdbc.queryForObject(INSERT, Long.class,
                userId, name, tokenHash, tokenPrefix, timestamp(expiresAt));
        if (id == null) {
            throw new IllegalStateException("PostgreSQL не вернул идентификатор токена");
        }
        return id;
    }

    /**
     * Отзывает токен владельца. Повторный отзыв не меняет сохранённый момент.
     * Возвращает {@code false}, если токена нет или он принадлежит другому пользователю.
     */
    public boolean revoke(long id, long userId, Instant moment) {
        return jdbc.update(REVOKE, timestamp(moment), id, userId) > 0;
    }

    /**
     * Обновляет момент последнего использования, но не чаще, чем раз в минуту: запись
     * выполняется, только если прежний момент старше {@code notAfter}.
     * Возвращает {@code false}, если обновление не потребовалось.
     */
    public boolean touchLastUsed(long id, Instant moment, Instant notAfter) {
        return jdbc.update(TOUCH_LAST_USED, timestamp(moment), id, timestamp(notAfter)) > 0;
    }

    private static OffsetDateTime timestamp(Instant moment) {
        return OffsetDateTime.ofInstant(moment, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet resultSet, String column) throws SQLException {
        OffsetDateTime value = resultSet.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static ApiTokenRecord mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new ApiTokenRecord(
                resultSet.getLong("id"),
                resultSet.getLong("user_id"),
                resultSet.getString("name"),
                resultSet.getString("token_hash"),
                resultSet.getString("token_prefix"),
                instant(resultSet, "created_at"),
                instant(resultSet, "last_used_at"),
                instant(resultSet, "expires_at"),
                instant(resultSet, "revoked_at"));
    }
}
