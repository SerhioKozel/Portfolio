package by.strimka.web.exception;

import by.strimka.web.dto.InputErrorDto;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

/**
 * Преобразует исключения REST-слоя в ProblemDetail с нужным кодом ответа.
 * Действует только для REST-контроллеров: страницы обрабатываются отдельно.
 */
@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {

    private static final Logger log = LogManager.getLogger(ApiExceptionHandler.class);

    private static final long FILE_LINE = 0;

    /**
     * Ошибка файла или отсутствие оцениваемых команд — 400 со списком ошибок входа.
     */
    @ExceptionHandler(InvalidCsvDataException.class)
    public ProblemDetail handleInvalidCsv(InvalidCsvDataException exception) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "входные данные отклонены");
        detail.setTitle("Ошибка входных данных");
        detail.setProperty("errors", exception.errors().stream().map(InputErrorDto::from).toList());
        return detail;
    }

    /**
     * Ошибка проверки данных CRUD API — 400 со списком полей и сообщений.
     */
    @ExceptionHandler(InvalidApiDataException.class)
    public ProblemDetail handleInvalidApiData(InvalidApiDataException exception) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "данные запроса отклонены");
        detail.setTitle("Ошибка входных данных");
        detail.setProperty("errors", exception.errors());
        return detail;
    }

    /**
     * Команда или период не найдены — 404.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException exception) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,
                exception.getMessage());
        detail.setTitle("Не найдено");
        return detail;
    }

    /**
     * Занятое название команды или существующий период — 409.
     */
    @ExceptionHandler(ConflictException.class)
    public ProblemDetail handleConflict(ConflictException exception) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                exception.getMessage());
        detail.setTitle("Конфликт");
        return detail;
    }

    /**
     * Отсутствие обязательной части file — 400.
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ProblemDetail handleMissingPart(MissingServletRequestPartException exception) {
        String message = "часть file обязательна";
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
        detail.setTitle("Ошибка входных данных");
        detail.setProperty("errors", List.of(new InputErrorDto(FILE_LINE, "file", message)));
        return detail;
    }

    /**
     * Непредвиденная ошибка — 500 с общим описанием, подробности только в логе.
     * Стандартные ошибки Spring, например 415, сохраняют свой код и тело.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception) {
        if (exception instanceof ErrorResponse errorResponse) {
            ProblemDetail detail = errorResponse.getBody();
            if (detail == null) {
                detail = ProblemDetail.forStatus(errorResponse.getStatusCode());
                detail.setDetail(exception.getMessage());
            }
            return ResponseEntity.status(errorResponse.getStatusCode()).body(detail);
        }
        log.error("внутренняя ошибка REST-запроса", exception);
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "внутренняя ошибка сервиса");
        detail.setTitle("Внутренняя ошибка");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(detail);
    }
}
