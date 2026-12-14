package by.strimka.web.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

/**
 * Выпускает API-токены вида {@code mtr_<43 base64url>} и считает их SHA-256-хеш.
 * Исходное значение показывается пользователю один раз и в базе не хранится.
 */
@Component
public class ApiTokenGenerator {

    private static final String PREFIX = "mtr_";
    private static final int TOKEN_BYTES = 32;
    private static final int PREFIX_LENGTH = 12;

    private final SecureRandom random = new SecureRandom();

    /**
     * Выпускает новый токен вместе с его хешем и префиксом.
     */
    public GeneratedToken generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        return new GeneratedToken(token, hash(token), token.substring(0, PREFIX_LENGTH));
    }

    /**
     * Считает SHA-256-хеш переданного токена в hex.
     */
    public String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 недоступен в этой JVM", exception);
        }
    }

    /**
     * Новый токен: исходное значение, хеш для базы и префикс для списка.
     *
     * @param token исходное значение, показывается один раз
     * @param hash SHA-256-хеш в hex
     * @param prefix первые 12 символов токена
     */
    public record GeneratedToken(String token, String hash, String prefix) {
    }
}
