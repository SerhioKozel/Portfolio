package by.strimka.web.service;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.TestUsers;
import by.strimka.storage.ApiTokenRecord;
import by.strimka.storage.ApiTokenRepository;
import by.strimka.storage.UserRepository;
import by.strimka.web.WebApplication;
import by.strimka.web.dto.ApiTokenCreateRequest;
import by.strimka.web.dto.ApiTokenCreatedResponse;
import by.strimka.web.dto.ApiTokenResponse;
import by.strimka.web.exception.ConflictException;
import by.strimka.web.exception.InvalidApiDataException;
import by.strimka.web.exception.ResourceNotFoundException;
import by.strimka.web.security.ApiTokenGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@Tag("integration")
@SpringBootTest(classes = WebApplication.class)
@Transactional
class ApiTokenServiceIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private ApiTokenService service;

    @Autowired
    private ApiTokenRepository repository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApiTokenGenerator generator;

    @Test
    @DisplayName("Выпуск возвращает токен один раз, в базе остаются хеш и префикс")
    void create_returnsTokenAndStoresOnlyHash() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();

            ApiTokenCreatedResponse created = service.create(userId,
                    new ApiTokenCreateRequest("CLI", null));

            assertTrue(created.token().startsWith("mtr_"));
            assertEquals(created.token().substring(0, 12), created.prefix());
            ApiTokenRecord stored = repository.findByIdAndUserId(created.id(), userId).orElseThrow();
            assertEquals(generator.hash(created.token()), stored.tokenHash());
            assertNotEquals(created.token(), stored.tokenHash());
            assertEquals("CLI", stored.name());
            assertTrue(stored.expiresAt().isAfter(Instant.now().plus(Duration.ofDays(89))));
            assertTrue(stored.expiresAt().isBefore(Instant.now().plus(Duration.ofDays(91))));
            assertTrue(repository.findActiveByHash(created.token(), Instant.now()).isEmpty());
        });
    }

    @Test
    @DisplayName("Срок жизни по умолчанию — 90 дней, границы 1 и 365 принимаются")
    void create_acceptsTtlBounds() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            Instant now = Instant.now();

            ApiTokenCreatedResponse oneDay = service.create(userId,
                    new ApiTokenCreateRequest("short", 1));
            ApiTokenCreatedResponse year = service.create(userId,
                    new ApiTokenCreateRequest("long", 365));

            assertTrue(oneDay.expiresAt().isBefore(now.plus(Duration.ofDays(2))));
            assertTrue(oneDay.expiresAt().isAfter(now.plus(Duration.ofHours(23))));
            assertTrue(year.expiresAt().isAfter(now.plus(Duration.ofDays(364))));
            assertTrue(year.expiresAt().isBefore(now.plus(Duration.ofDays(366))));
        });
    }

    @Test
    @DisplayName("Срок жизни вне диапазона отклоняется с ошибкой поля ttlDays")
    void create_rejectsInvalidTtl() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();

            InvalidApiDataException zero = assertThrows(InvalidApiDataException.class,
                    () -> service.create(userId, new ApiTokenCreateRequest("zero", 0)));
            InvalidApiDataException tooLong = assertThrows(InvalidApiDataException.class,
                    () -> service.create(userId, new ApiTokenCreateRequest("long", 366)));

            assertEquals("ttlDays", zero.errors().get(0).field());
            assertEquals("ttlDays", tooLong.errors().get(0).field());
            assertTrue(service.list(userId).isEmpty());
        });
    }

    @Test
    @DisplayName("Пустое имя токена отклоняется")
    void create_rejectsBlankName() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();

            InvalidApiDataException blank = assertThrows(InvalidApiDataException.class,
                    () -> service.create(userId, new ApiTokenCreateRequest("   ", null)));
            InvalidApiDataException missing = assertThrows(InvalidApiDataException.class,
                    () -> service.create(userId, new ApiTokenCreateRequest(null, null)));

            assertEquals("name", blank.errors().get(0).field());
            assertEquals("name", missing.errors().get(0).field());
        });
    }

    @Test
    @DisplayName("Повторное имя токена у пользователя даёт конфликт")
    void create_rejectsDuplicateName() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            service.create(userId, new ApiTokenCreateRequest("CLI", null));

            assertThrows(ConflictException.class,
                    () -> service.create(userId, new ApiTokenCreateRequest("CLI", null)));
        });
    }

    @Test
    @DisplayName("Список содержит только метаданные своих токенов")
    void list_returnsOwnTokensWithoutSecrets() {
        assertTimeout(HANG_GUARD, () -> {
            long owner = createUser();
            long other = createUser();
            service.create(owner, new ApiTokenCreateRequest("first", null));
            service.create(owner, new ApiTokenCreateRequest("second", 30));
            service.create(other, new ApiTokenCreateRequest("foreign", null));

            List<ApiTokenResponse> tokens = service.list(owner);

            assertEquals(2, tokens.size());
            assertEquals(List.of("second", "first"), tokens.stream().map(ApiTokenResponse::name)
                    .toList());
            tokens.forEach(token -> {
                assertEquals(12, token.prefix().length());
                assertNull(token.lastUsedAt());
            });
        });
    }

    @Test
    @DisplayName("Отзыв своего токена прекращает аутентификацию, чужой токен не находится")
    void revoke_stopsAuthentication() {
        assertTimeout(HANG_GUARD, () -> {
            long owner = createUser();
            long other = createUser();
            ApiTokenCreatedResponse created = service.create(owner,
                    new ApiTokenCreateRequest("CLI", null));

            assertThrows(ResourceNotFoundException.class,
                    () -> service.revoke(other, created.id()));

            service.revoke(owner, created.id());

            assertTrue(service.authenticate(created.token()).isEmpty());
            assertNotNull(repository.findByIdAndUserId(created.id(), owner).orElseThrow()
                    .revokedAt());
        });
    }

    @Test
    @DisplayName("Аутентификация проходит только для активного токена")
    void authenticate_acceptsOnlyActiveToken() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            ApiTokenCreatedResponse active = service.create(userId,
                    new ApiTokenCreateRequest("active", null));
            ApiTokenCreatedResponse revoked = service.create(userId,
                    new ApiTokenCreateRequest("revoked", null));
            service.revoke(userId, revoked.id());
            final long expiredId = repository.insert(userId, "expired",
                    generator.hash("mtr_expired"), "mtr_expired", Instant.now().minusSeconds(1));

            assertEquals(userId, service.authenticate(active.token()).orElseThrow().userId());
            assertTrue(service.authenticate(revoked.token()).isEmpty());
            assertTrue(service.authenticate("mtr_expired").isEmpty());
            assertTrue(service.authenticate("mtr_unknown").isEmpty());
            assertTrue(service.authenticate(null).isEmpty());
            assertTrue(service.authenticate("  ").isEmpty());
            assertTrue(repository.findByIdAndUserId(expiredId, userId).isPresent());
        });
    }

    @Test
    @DisplayName("Последнее использование записывается не чаще раза в минуту")
    void authenticate_touchesLastUsedOncePerMinute() {
        assertTimeout(HANG_GUARD, () -> {
            long userId = createUser();
            ApiTokenCreatedResponse created = service.create(userId,
                    new ApiTokenCreateRequest("CLI", null));

            service.authenticate(created.token());
            Instant firstUse = repository.findByIdAndUserId(created.id(), userId).orElseThrow()
                    .lastUsedAt();
            assertNotNull(firstUse);

            service.authenticate(created.token());
            Instant secondUse = repository.findByIdAndUserId(created.id(), userId).orElseThrow()
                    .lastUsedAt();

            assertEquals(firstUse, secondUse);
        });
    }

    private long createUser() {
        String username = TestUsers.unique("tok_");
        userRepository.insert(username, username + "@example.com", "{bcrypt}hash");
        return userRepository.findByUsername(username).orElseThrow().id();
    }
}
