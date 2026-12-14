package by.strimka.web.service;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.storage.UserAccount;
import by.strimka.storage.UserRepository;
import by.strimka.web.exception.UsernameTakenException;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;

@Tag("integration")
@SpringBootTest
class UserAccountServiceIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private UserAccountService service;

    @Autowired
    private UserRepository repository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Регистрация сохраняет пользователя и BCrypt-хеш пароля")
    void register_storesHash() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = "user_" + UUID.randomUUID();
            service.register(username, "qa@example.com", "password1");

            UserAccount account = repository.findByUsername(username).orElseThrow();
            assertNotEquals("password1", account.passwordHash());
            assertTrue(passwordEncoder.matches("password1", account.passwordHash()));
            assertTrue(account.passwordHash().startsWith("$2"));
        });
    }

    @Test
    @DisplayName("Поиск пользователя не зависит от регистра")
    void findByUsername_isCaseInsensitive() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = "Case_" + UUID.randomUUID();
            service.register(username, null, "password1");
            assertTrue(repository.findByUsername(username.toLowerCase()).isPresent());
        });
    }

    @Test
    @DisplayName("Занятое имя отклоняется без учёта регистра")
    void register_rejectsDuplicateUsername() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = "Dup_" + UUID.randomUUID();
            service.register(username, null, "password1");
            assertThrows(UsernameTakenException.class,
                    () -> service.register(username.toUpperCase(), null, "password1"));
        });
    }

    @Test
    @DisplayName("Пустой email сохраняется как null")
    void register_storesNullForBlankEmail() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = "mail_" + UUID.randomUUID();
            service.register(username, "  ", "password1");
            assertNull(repository.findByUsername(username).orElseThrow().email());
        });
    }
}
