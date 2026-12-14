package by.strimka.web.security;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class ApiTokenGeneratorTest {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("mtr_[A-Za-z0-9_-]{43}");
    private static final Pattern HASH_PATTERN = Pattern.compile("[0-9a-f]{64}");

    private final ApiTokenGenerator generator = new ApiTokenGenerator();

    @Test
    @DisplayName("Токен имеет префикс mtr_ и 43 символа base64url после него")
    void generate_buildsUrlSafeToken() {
        assertTimeout(HANG_GUARD, () -> {
            ApiTokenGenerator.GeneratedToken generated = generator.generate();

            assertTrue(TOKEN_PATTERN.matcher(generated.token()).matches());
            assertEquals(47, generated.token().length());
            assertEquals(generated.token().substring(0, 12), generated.prefix());
        });
    }

    @Test
    @DisplayName("Хеш токена — 64 hex-символа и не совпадает с самим токеном")
    void generate_hashesToken() {
        assertTimeout(HANG_GUARD, () -> {
            ApiTokenGenerator.GeneratedToken generated = generator.generate();

            assertTrue(HASH_PATTERN.matcher(generated.hash()).matches());
            assertNotEquals(generated.token(), generated.hash());
            assertEquals(generated.hash(), generator.hash(generated.token()));
        });
    }

    @Test
    @DisplayName("Повторный хеш того же токена стабилен")
    void hash_isStable() {
        assertTimeout(HANG_GUARD, () -> {
            String token = generator.generate().token();

            assertEquals(generator.hash(token), generator.hash(token));
        });
    }

    @Test
    @DisplayName("Каждый выпуск даёт новый токен и новый хеш")
    void generate_producesUniqueTokens() {
        assertTimeout(HANG_GUARD, () -> {
            Set<String> tokens = new HashSet<>();
            Set<String> hashes = new HashSet<>();

            for (int index = 0; index < 1000; index++) {
                ApiTokenGenerator.GeneratedToken generated = generator.generate();
                tokens.add(generated.token());
                hashes.add(generated.hash());
            }

            assertEquals(1000, tokens.size());
            assertEquals(1000, hashes.size());
        });
    }
}
