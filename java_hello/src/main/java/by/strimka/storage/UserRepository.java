package by.strimka.storage;

import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Доступ к таблице учётных записей. Поиск имени регистронезависимый: в PostgreSQL
 * для этого используется индекс по {@code LOWER(username)}.
 */
@Repository
public class UserRepository {

    private static final String SELECT_BY_USERNAME =
            "SELECT id, username, email, password_hash FROM users WHERE LOWER(username) = LOWER(?)";
    private static final String SELECT_BY_ID =
            "SELECT id, username, email, password_hash FROM users WHERE id = ?";
    private static final String EXISTS_BY_USERNAME =
            "SELECT COUNT(*) FROM users WHERE LOWER(username) = LOWER(?)";
    private static final String INSERT_USER =
            "INSERT INTO users (username, email, password_hash) VALUES (?, ?, ?)";

    private final JdbcTemplate jdbc;

    /**
     * Создаёт репозиторий поверх источника данных PostgreSQL.
     */
    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Ищет пользователя по имени без учёта регистра.
     */
    public Optional<UserAccount> findByUsername(String username) {
        List<UserAccount> found = jdbc.query(SELECT_BY_USERNAME,
                (resultSet, rowNumber) -> new UserAccount(
                        resultSet.getLong("id"),
                        resultSet.getString("username"),
                        resultSet.getString("email"),
                        resultSet.getString("password_hash")),
                username);
        return found.stream().findFirst();
    }

    /**
     * Ищет пользователя по идентификатору. Нужно фильтру Bearer-токена, чтобы
     * аутентифицировать запрос от имени владельца токена.
     */
    public Optional<UserAccount> findById(long id) {
        List<UserAccount> found = jdbc.query(SELECT_BY_ID,
                (resultSet, rowNumber) -> new UserAccount(
                        resultSet.getLong("id"),
                        resultSet.getString("username"),
                        resultSet.getString("email"),
                        resultSet.getString("password_hash")),
                id);
        return found.stream().findFirst();
    }

    /**
     * Проверяет, занято ли имя без учёта регистра.
     */
    public boolean existsByUsername(String username) {
        Integer count = jdbc.queryForObject(EXISTS_BY_USERNAME, Integer.class, username);
        return count != null && count > 0;
    }

    /**
     * Добавляет учётную запись. Нарушение уникальности имени приходит как
     * {@link org.springframework.dao.DataIntegrityViolationException}.
     */
    public void insert(String username, String email, String passwordHash) {
        jdbc.update(INSERT_USER, username, email, passwordHash);
    }
}
