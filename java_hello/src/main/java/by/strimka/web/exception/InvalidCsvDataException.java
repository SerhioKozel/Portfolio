package by.strimka.web.exception;

import by.strimka.input.CsvReadError;
import java.util.List;

/**
 * Ошибка входного CSV, при которой отчёт не создаётся: ошибка файла
 * или отсутствие команд, которые можно оценить.
 */
public class InvalidCsvDataException extends RuntimeException {

    private final List<CsvReadError> errors;

    /**
     * Создаёт исключение со списком ошибок входа.
     */
    public InvalidCsvDataException(List<CsvReadError> errors) {
        super("входные данные отклонены");
        this.errors = List.copyOf(errors);
    }

    /**
     * Создаёт исключение с одной ошибкой уровня файла.
     */
    public static InvalidCsvDataException fileLevel(String message) {
        return new InvalidCsvDataException(List.of(new CsvReadError(0, null, message)));
    }

    /**
     * Ошибки входа в порядке появления в файле.
     */
    public List<CsvReadError> errors() {
        return errors;
    }
}
