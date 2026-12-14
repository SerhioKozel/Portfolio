package by.strimka.web.exception;

/**
 * Конфликт уникальности: занятое имя команды или существующий период. Ответ API — 409.
 */
public class ConflictException extends RuntimeException {

    /**
     * Создаёт исключение с описанием конфликта.
     */
    public ConflictException(String message) {
        super(message);
    }
}
