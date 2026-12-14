package by.strimka.storage;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.TestUsers;
import by.strimka.web.WebApplication;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Tag("integration")
@SpringBootTest(classes = WebApplication.class)
@Transactional
class ApiTokenRepositoryIntegrationTest extends PostgresIntegrationTest {

    private static final Instant EXPIRES_AT = Instant.now().plus(Duration.ofDays(90));
    private static final String PREFIX = "mtr_abcd1234";

    @Autowired
    private ApiTokenRepository repository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @DisplayName("Токен сохраняется с метаданными и читается по владельцу")
    void insert_findsByOwner() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            String hash = uniqueHash();
            long id = repository.insert(userId, "CLI", hash, PREFIX, EXPIRES_AT);

            ApiTokenRecord stored = repository.findByIdAndUserId(id, userId).orElseThrow();

            assertEquals(userId, stored.userId());
            assertEquals("CLI", stored.name());
            assertEquals(hash, stored.tokenHash());
            assertEquals(PREFIX, stored.tokenPrefix());
            assertNotNull(stored.createdAt());
            assertNull(stored.lastUsedAt());
            assertNull(stored.revokedAt());
            assertTrue(stored.expiresAt().isAfter(Instant.now()));

            List<ApiTokenRecord> tokens = repository.findByUserId(userId);
            assertEquals(1, tokens.size());
            assertEquals(id, tokens.get(0).id());
        });
    }

    @Test
    @DisplayName("Список владельца не содержит чужие токены")
    void findByUserId_excludesOtherUsers() {
        assertTimeout(HANG_GUARD, () -> {
            long owner = createUser();
            long other = createUser();
            long id = repository.insert(owner, "CI", uniqueHash(), PREFIX, EXPIRES_AT);

            assertEquals(id, repository.findByUserId(owner).get(0).id());
            assertTrue(repository.findByUserId(other).isEmpty());
            assertTrue(repository.findByIdAndUserId(id, other).isEmpty());
        });
    }

    @Test
    @DisplayName("Активный токен находится по хешу, истёкший и отозванный — нет")
    void findActiveByHash_checksExpiryAndRevocation() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            String activeHash = uniqueHash();
            long activeId = repository.insert(userId, "active", activeHash, PREFIX, EXPIRES_AT);
            String expiredHash = uniqueHash();
            repository.insert(userId, "expired", expiredHash, PREFIX, Instant.now().minusSeconds(1));
            String revokedHash = uniqueHash();
            long revokedId = repository.insert(userId, "revoked", revokedHash, PREFIX, EXPIRES_AT);
            assertTrue(repository.revoke(revokedId, userId, Instant.now()));

            assertEquals(activeId,
                    repository.findActiveByHash(activeHash, Instant.now()).orElseThrow().id());
            assertTrue(repository.findActiveByHash(expiredHash, Instant.now()).isEmpty());
            assertTrue(repository.findActiveByHash(revokedHash, Instant.now()).isEmpty());
        });
    }

    @Test
    @DisplayName("Отзыв действует сразу, повторный отзыв не меняет момент")
    void revoke_marksTokenOnce() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            String hash = uniqueHash();
            long id = repository.insert(userId, "CLI", hash, PREFIX, EXPIRES_AT);
            Instant first = Instant.now().truncatedTo(ChronoUnit.MICROS);

            assertTrue(repository.revoke(id, userId, first));
            assertFalse(repository.findActiveByHash(hash, Instant.now()).isPresent());
            Instant stored = repository.findByIdAndUserId(id, userId).orElseThrow().revokedAt();
            assertEquals(first, stored);

            assertTrue(repository.revoke(id, userId, first.plusSeconds(60)));
            assertEquals(stored,
                    repository.findByIdAndUserId(id, userId).orElseThrow().revokedAt());
        });
    }

    @Test
    @DisplayName("Чужой токен нельзя отозвать")
    void revoke_rejectsForeignToken() {
        assertTimeout(HANG_GUARD, () -> {
            long owner = createUser();
            long other = createUser();
            String hash = uniqueHash();
            long id = repository.insert(owner, "CLI", hash, PREFIX, EXPIRES_AT);

            assertFalse(repository.revoke(id, other, Instant.now()));
            assertTrue(repository.findActiveByHash(hash, Instant.now()).isPresent());
        });
    }

    @Test
    @DisplayName("Повторное имя токена у владельца отклоняется")
    void insert_rejectsDuplicateNameForSameUser() {
        assertTimeout(HANG_GUARD, () -> {
            long owner = createUser();
            repository.insert(owner, "CLI", uniqueHash(), PREFIX, EXPIRES_AT);

            assertThrows(DataIntegrityViolationException.class,
                    () -> repository.insert(owner, "CLI", uniqueHash(), PREFIX, EXPIRES_AT));
        });
    }

    @Test
    @DisplayName("Одинаковое имя допустимо у разных владельцев")
    void insert_allowsSameNameForDifferentUsers() {
        assertTimeout(HANG_GUARD, () -> {
            long owner = createUser();
            long other = createUser();

            repository.insert(owner, "CLI", uniqueHash(), PREFIX, EXPIRES_AT);
            repository.insert(other, "CLI", uniqueHash(), PREFIX, EXPIRES_AT);

            assertEquals(1, repository.findByUserId(other).size());
        });
    }

    @Test
    @DisplayName("Последнее использование обновляется не чаще раза в минуту")
    void touchLastUsed_respectsThreshold() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            long id = repository.insert(userId, "CLI", uniqueHash(), PREFIX, EXPIRES_AT);
            Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);

            assertTrue(repository.touchLastUsed(id, now, now.minus(Duration.ofMinutes(1))));
            Instant stored = repository.findByIdAndUserId(id, userId).orElseThrow().lastUsedAt();
            assertEquals(now, stored);

            assertFalse(repository.touchLastUsed(id, now.plusSeconds(5), now));
            assertEquals(stored,
                    repository.findByIdAndUserId(id, userId).orElseThrow().lastUsedAt());
        });
    }

    @Test
    @DisplayName("Удаление пользователя удаляет его токены")
    void deleteUser_cascadesTokens() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            repository.insert(userId, "CLI", uniqueHash(), PREFIX, EXPIRES_AT);

            jdbc.update("DELETE FROM users WHERE id = ?", userId);

            assertTrue(repository.findByUserId(userId).isEmpty());
        });
    }

    private long createUser() {
        String username = TestUsers.unique("tok_");
        userRepository.insert(username, username + "@example.com", "{bcrypt}hash");
        return userRepository.findByUsername(username).orElseThrow().id();
    }

    private static String uniqueHash() {
        return (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
    }
}
