package by.strimka.helpers;

import java.util.UUID;

/**
 * Короткие уникальные имена пользователей для тестов. Длина не превышает
 * ограничение формы регистрации в 32 символа.
 */
public final class TestUsers {

    private static final int MAX_LENGTH = 32;
    private static final int SUFFIX_LENGTH = 12;

    private TestUsers() {
    }

    /**
     * Возвращает имя вида {@code prefix + 12 hex-символов}, обрезанное до 32 символов.
     */
    public static String unique(String prefix) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, SUFFIX_LENGTH);
        String name = prefix + suffix;
        return name.length() > MAX_LENGTH ? name.substring(0, MAX_LENGTH) : name;
    }
}
