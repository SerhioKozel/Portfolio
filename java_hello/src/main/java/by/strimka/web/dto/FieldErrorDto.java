package by.strimka.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Ошибка проверки одного поля REST-запроса.
 */
@Schema(description = "Поле и описание ошибки")
public record FieldErrorDto(
        @Schema(description = "Имя поля запроса") String field,
        @Schema(description = "Описание ошибки") String message) {
}
