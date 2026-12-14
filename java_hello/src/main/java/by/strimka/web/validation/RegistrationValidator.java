package by.strimka.web.validation;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Проверяет поля формы регистрации. Сообщения показываются пользователю на русском.
 */
@Component
public final class RegistrationValidator {

    /** Минимальная длина имени пользователя. */
    public static final int MIN_USERNAME = 3;
    /** Максимальная длина имени пользователя. */
    public static final int MAX_USERNAME = 32;
    /** Минимальная длина пароля. */
    public static final int MIN_PASSWORD = 8;
    /** Максимальная длина пароля в байтах: BCrypt учитывает не больше 72 байт. */
    public static final int MAX_PASSWORD_BYTES = 72;
    /** Максимальная длина email. */
    public static final int MAX_EMAIL = 254;

    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_.-]+");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    /**
     * Возвращает ошибки по полям. Пустая карта означает, что данные корректны.
     *
     * @param username имя пользователя
     * @param email необязательный email
     * @param password пароль
     * @param confirmation повтор пароля
     */
    public Map<String, String> validate(String username, String email, String password, String confirmation) {
        Map<String, String> errors = new LinkedHashMap<>();
        String name = username == null ? "" : username.trim();
        if (name.isEmpty()) {
            errors.put("username", "укажите имя пользователя");
        } else if (name.length() < MIN_USERNAME || name.length() > MAX_USERNAME) {
            errors.put("username", "имя пользователя должно быть от 3 до 32 символов");
        } else if (!USERNAME_PATTERN.matcher(name).matches()) {
            errors.put("username", "имя пользователя: только латиница, цифры, точка, дефис и подчёркивание");
        }
        String mail = email == null ? "" : email.trim();
        if (!mail.isEmpty()) {
            if (mail.length() > MAX_EMAIL) {
                errors.put("email", "email слишком длинный");
            } else if (!EMAIL_PATTERN.matcher(mail).matches()) {
                errors.put("email", "укажите корректный email или оставьте поле пустым");
            }
        }
        String secret = password == null ? "" : password;
        if (secret.isEmpty()) {
            errors.put("password", "укажите пароль");
        } else if (secret.length() < MIN_PASSWORD) {
            errors.put("password", "пароль должен быть не короче 8 символов");
        } else if (secret.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            errors.put("password", "пароль слишком длинный");
        }
        String repeat = confirmation == null ? "" : confirmation;
        if (!secret.equals(repeat)) {
            errors.put("confirmation", "пароли не совпадают");
        }
        return errors;
    }
}
