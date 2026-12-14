package by.strimka.storage;

import by.strimka.domain.Criticality;
import java.time.Instant;

/**
 * Команда, сохранённая в PostgreSQL.
 *
 * @param id идентификатор команды
 * @param name название команды, уникальное с учётом регистра
 * @param purpose назначение команды
 * @param criticality критичность команды
 * @param createdAt момент создания записи
 * @param updatedAt момент последнего изменения записи
 */
public record TeamRecord(
        long id,
        String name,
        String purpose,
        Criticality criticality,
        Instant createdAt,
        Instant updatedAt) {
}
