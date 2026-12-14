package by.strimka.web.service;

import by.strimka.storage.ApiTokenRecord;
import by.strimka.storage.ApiTokenRepository;
import by.strimka.web.dto.ApiTokenCreateRequest;
import by.strimka.web.dto.ApiTokenCreatedResponse;
import by.strimka.web.dto.ApiTokenResponse;
import by.strimka.web.dto.FieldErrorDto;
import by.strimka.web.exception.ConflictException;
import by.strimka.web.exception.InvalidApiDataException;
import by.strimka.web.exception.ResourceNotFoundException;
import by.strimka.web.security.ApiTokenGenerator;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Выпуск, просмотр и отзыв API-токенов, а также проверка Bearer-токена для фильтра
 * безопасности. Исходное значение токена существует только в ответе на выпуск.
 */
@Service
public class ApiTokenService {

    /**
     * Срок жизни нового токена по умолчанию, дней.
     */
    public static final int DEFAULT_TTL_DAYS = 90;
    /**
     * Минимальный срок жизни токена, дней.
     */
    public static final int MIN_TTL_DAYS = 1;
    /**
     * Максимальный срок жизни токена, дней.
     */
    public static final int MAX_TTL_DAYS = 365;

    private static final int MAX_NAME_LENGTH = 100;
    private static final Duration TOUCH_INTERVAL = Duration.ofMinutes(1);

    private final ApiTokenRepository repository;
    private final ApiTokenGenerator generator;

    /**
     * Создаёт сервис поверх репозитория токенов и генератора.
     */
    public ApiTokenService(ApiTokenRepository repository, ApiTokenGenerator generator) {
        this.repository = repository;
        this.generator = generator;
    }

    /**
     * Выпускает токен. Имя обязательно и уникально у пользователя, срок — от 1 до 365 дней.
     */
    @Transactional
    public ApiTokenCreatedResponse create(long userId, ApiTokenCreateRequest request) {
        String name = validateName(request.name());
        int ttlDays = ttlDays(request.ttlDays());
        Instant expiresAt = Instant.now().plus(Duration.ofDays(ttlDays));
        ApiTokenGenerator.GeneratedToken generated = generator.generate();
        try {
            long id = repository.insert(userId, name, generated.hash(), generated.prefix(),
                    expiresAt);
            ApiTokenRecord record = repository.findByIdAndUserId(id, userId).orElseThrow();
            return ApiTokenCreatedResponse.from(record, generated.token());
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("токен с именем «" + name + "» уже существует");
        }
    }

    /**
     * Возвращает метаданные токенов пользователя в порядке выпуска.
     */
    @Transactional(readOnly = true)
    public List<ApiTokenResponse> list(long userId) {
        return repository.findByUserId(userId).stream().map(ApiTokenResponse::from).toList();
    }

    /**
     * Отзывает токен пользователя. Чужой или неизвестный токен даёт
     * {@link ResourceNotFoundException}.
     */
    @Transactional
    public void revoke(long userId, long tokenId) {
        repository.findByIdAndUserId(tokenId, userId).orElseThrow(
                () -> new ResourceNotFoundException("токен не найден"));
        repository.revoke(tokenId, userId, Instant.now());
    }

    /**
     * Проверяет Bearer-токен: ищет активный токен по хешу и отмечает использование
     * не чаще раза в минуту.
     */
    @Transactional
    public Optional<ApiTokenRecord> authenticate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        Instant now = Instant.now();
        Optional<ApiTokenRecord> found = repository.findActiveByHash(generator.hash(rawToken), now);
        found.ifPresent(record ->
                repository.touchLastUsed(record.id(), now, now.minus(TOUCH_INTERVAL)));
        return found;
    }

    private static String validateName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        List<FieldErrorDto> errors = new ArrayList<>();
        if (name.isEmpty()) {
            errors.add(new FieldErrorDto("name", "укажите имя токена"));
        } else if (name.length() > MAX_NAME_LENGTH) {
            errors.add(new FieldErrorDto("name",
                    "имя токена длиннее " + MAX_NAME_LENGTH + " символов"));
        }
        if (!errors.isEmpty()) {
            throw new InvalidApiDataException(errors);
        }
        return name;
    }

    private static int ttlDays(Integer requested) {
        if (requested == null) {
            return DEFAULT_TTL_DAYS;
        }
        if (requested < MIN_TTL_DAYS || requested > MAX_TTL_DAYS) {
            throw new InvalidApiDataException(List.of(new FieldErrorDto("ttlDays",
                    "срок жизни должен быть от " + MIN_TTL_DAYS + " до " + MAX_TTL_DAYS
                            + " дней")));
        }
        return requested;
    }
}
