package by.strimka.storage;

import java.time.Instant;

/**
 * API-токен, сохранённый в PostgreSQL. Исходное значение токена в базе не хранится:
 * только SHA-256-хеш и короткий префикс для показа пользователю.
 *
 * @param id идентификатор токена
 * @param userId владелец токена
 * @param name имя токена, уникальное в пределах владельца
 * @param tokenHash SHA-256-хеш исходного токена в hex
 * @param tokenPrefix короткий префикс токена для списка
 * @param createdAt момент выпуска
 * @param lastUsedAt момент последнего использования или {@code null}, если токен не применялся
 * @param expiresAt момент истечения срока действия
 * @param revokedAt момент отзыва или {@code null}, если токен не отозван
 */
public record ApiTokenRecord(
        long id,
        long userId,
        String name,
        String tokenHash,
        String tokenPrefix,
        Instant createdAt,
        Instant lastUsedAt,
        Instant expiresAt,
        Instant revokedAt) {
}
