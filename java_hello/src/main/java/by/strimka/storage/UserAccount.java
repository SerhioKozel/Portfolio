package by.strimka.storage;

/**
 * Учётная запись пользователя, прочитанная из базы.
 *
 * @param id идентификатор записи
 * @param username имя пользователя
 * @param email необязательный email
 * @param passwordHash BCrypt-хеш пароля
 */
public record UserAccount(long id, String username, String email, String passwordHash) {
}
