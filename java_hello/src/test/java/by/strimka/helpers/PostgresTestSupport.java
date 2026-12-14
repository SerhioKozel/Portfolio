package by.strimka.helpers;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Один контейнер PostgreSQL на всю тестовую JVM. Схему применяет Flyway при
 * старте контекста Spring, поэтому тесты видят ту же структуру, что и приложение.
 */
public final class PostgresTestSupport {

    private static final String IMAGE = "postgres:18.7-alpine";
    private static final PostgreSQLContainer CONTAINER =
            new PostgreSQLContainer(DockerImageName.parse(IMAGE))
                    .withDatabaseName("metrics")
                    .withUsername("metrics")
                    .withPassword("metrics");

    private PostgresTestSupport() {
    }

    /**
     * Запускает контейнер при первом обращении и возвращает его.
     */
    public static synchronized PostgreSQLContainer container() {
        if (!CONTAINER.isRunning()) {
            CONTAINER.start();
        }
        return CONTAINER;
    }

    /**
     * JDBC-адрес общего контейнера.
     */
    public static String jdbcUrl() {
        return container().getJdbcUrl();
    }

    /**
     * Имя пользователя базы в контейнере.
     */
    public static String username() {
        return container().getUsername();
    }

    /**
     * Пароль пользователя базы в контейнере.
     */
    public static String password() {
        return container().getPassword();
    }
}
