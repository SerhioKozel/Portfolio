package by.strimka.web.exception;

/**
 * Имя пользователя уже занято.
 */
public class UsernameTakenException extends RuntimeException {

    /**
     * Создаёт исключение с сообщением для пользователя.
     */
    public UsernameTakenException() {
        super("такое имя пользователя уже занято");
    }
}
