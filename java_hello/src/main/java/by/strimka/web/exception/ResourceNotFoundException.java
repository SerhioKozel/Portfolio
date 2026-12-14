package by.strimka.web.exception;

/**
 * Запрошенная команда или период не найдены. Ответ API — 404.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Создаёт исключение с описанием отсутствующего ресурса.
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
