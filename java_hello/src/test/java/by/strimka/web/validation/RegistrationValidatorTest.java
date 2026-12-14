package by.strimka.web.validation;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Tag("unit")
class RegistrationValidatorTest {

    private final RegistrationValidator validator = new RegistrationValidator();

    @Test
    @DisplayName("Корректные данные не дают ошибок")
    void validate_acceptsValidData() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Map<String, String> errors = validator.validate("qa-user_1", "qa@example.com", "password1", "password1");
            assertTrue(errors.isEmpty(), () -> "неожиданные ошибки: " + errors);
        });
    }

    @Test
    @DisplayName("Пустые имя и пароль отклоняются")
    void validate_rejectsBlankFields() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Map<String, String> errors = validator.validate(" ", null, "", "");
            assertTrue(errors.containsKey("username"));
            assertTrue(errors.containsKey("password"));
        });
    }

    @Test
    @DisplayName("Имя короче трёх и длиннее 32 символов отклоняется")
    void validate_rejectsUsernameLength() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            assertTrue(validator.validate("ab", null, "password1", "password1").containsKey("username"));
            assertTrue(validator.validate("a".repeat(33), null, "password1", "password1").containsKey("username"));
        });
    }

    @Test
    @DisplayName("Недопустимые символы в имени отклоняются")
    void validate_rejectsUsernameCharacters() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Map<String, String> errors = validator.validate("имя пользователя", null, "password1", "password1");
            assertTrue(errors.containsKey("username"));
        });
    }

    @Test
    @DisplayName("Пароль короче восьми и длиннее 72 символов отклоняется")
    void validate_rejectsPasswordLength() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            assertTrue(validator.validate("user", null, "short", "short").containsKey("password"));
            String longPassword = "a".repeat(73);
            assertTrue(validator.validate("user", null, longPassword, longPassword).containsKey("password"));
        });
    }

    @Test
    @DisplayName("Несовпадающие пароли отклоняются")
    void validate_rejectsConfirmationMismatch() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Map<String, String> errors = validator.validate("user", null, "password1", "password2");
            assertTrue(errors.containsKey("confirmation"));
        });
    }

    @Test
    @DisplayName("Некорректный и слишком длинный email отклоняется")
    void validate_rejectsBadEmail() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            assertTrue(validator.validate("user", "не-email", "password1", "password1").containsKey("email"));
            String longEmail = "a".repeat(250) + "@example.com";
            assertTrue(validator.validate("user", longEmail, "password1", "password1").containsKey("email"));
        });
    }

    @Test
    @DisplayName("Пустой email допустим и поля обрезаются")
    void validate_acceptsBlankEmailAndTrims() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Map<String, String> errors = validator.validate("  user_1  ", "  ", "password1", "password1");
            assertTrue(errors.isEmpty(), () -> "неожиданные ошибки: " + errors);
        });
    }

    @Test
    @DisplayName("Пароль длиной ровно 72 байта принимается и кодируется BCrypt")
    void validate_acceptsPasswordAtByteLimit() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String asciiPassword = "a".repeat(72);
            assertTrue(validator.validate("user", null, asciiPassword, asciiPassword).isEmpty());
            assertFalse(assertDoesNotThrow(
                    () -> new BCryptPasswordEncoder().encode(asciiPassword)).isBlank());

            String cyrillicPassword = "я".repeat(36);
            assertEquals(72, cyrillicPassword.getBytes(StandardCharsets.UTF_8).length);
            assertTrue(validator.validate("user", null, cyrillicPassword, cyrillicPassword).isEmpty());
            assertFalse(assertDoesNotThrow(
                    () -> new BCryptPasswordEncoder().encode(cyrillicPassword)).isBlank());
        });
    }

    @Test
    @DisplayName("Пароль длиннее 72 байт отклоняется и для ASCII, и для кириллицы")
    void validate_rejectsPasswordOverByteLimit() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String asciiPassword = "a".repeat(73);
            assertTrue(validator.validate("user", null, asciiPassword, asciiPassword).containsKey("password"));

            String cyrillicPassword = "я".repeat(37);
            assertEquals(74, cyrillicPassword.getBytes(StandardCharsets.UTF_8).length);
            assertTrue(validator.validate("user", null, cyrillicPassword, cyrillicPassword)
                    .containsKey("password"));
        });
    }
}
