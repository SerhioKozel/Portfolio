package by.strimka.web.exception;

import by.strimka.web.dto.FieldErrorDto;
import java.util.List;

/**
 * Ошибка проверки данных REST-запроса: список полей и сообщений для ответа 400.
 */
public class InvalidApiDataException extends RuntimeException {

    private final transient List<FieldErrorDto> errors;

    /**
     * Создаёт исключение с ошибками по полям.
     */
    public InvalidApiDataException(List<FieldErrorDto> errors) {
        super("данные запроса отклонены");
        this.errors = List.copyOf(errors);
    }

    /**
     * Возвращает ошибки по полям в порядке проверки.
     */
    public List<FieldErrorDto> errors() {
        return errors;
    }
}
