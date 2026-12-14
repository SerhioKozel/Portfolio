package by.strimka.storage;

import java.time.Instant;

/**
 * Метрики одной команды за один месяц, сохранённые в PostgreSQL.
 *
 * @param id идентификатор записи
 * @param teamId идентификатор команды
 * @param year год периода
 * @param month месяц периода
 * @param prodBugs количество багов в продакшене
 * @param closedTasks количество закрытых задач
 * @param testBugs количество багов, найденных тестированием
 * @param testingTime время тестирования
 * @param leadTime время выполнения задачи
 * @param changesLeadTime время доставки изменения
 * @param releases количество релизов
 * @param failures количество сбоев
 * @param mttr среднее время восстановления
 * @param createdAt момент создания записи
 * @param updatedAt момент последнего изменения записи
 */
public record MetricPeriodRecord(
        long id,
        long teamId,
        int year,
        int month,
        int prodBugs,
        int closedTasks,
        int testBugs,
        double testingTime,
        double leadTime,
        double changesLeadTime,
        int releases,
        int failures,
        double mttr,
        Instant createdAt,
        Instant updatedAt) {
}
