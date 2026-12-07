package by.strimka.web.dto;

import by.strimka.input.CsvReadError;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Ошибка входа в REST-ответе: строка, колонка и сообщение.
 */
@Schema(description = "Ошибка строки или файла")
public record InputErrorDto(
        @Schema(description = "Номер строки, 0 — ошибка файла") long line,
        @Schema(description = "Имя колонки, null — вся строка или файл") String column,
        @Schema(description = "Описание ошибки") String message) {

    /**
     * Преобразует доменную ошибку в DTO.
     */
    public static InputErrorDto from(CsvReadError error) {
        return new InputErrorDto(error.line(), error.column(), error.message());
    }
}
