package by.strimka.report;

import by.strimka.domain.PeriodRecord;
import by.strimka.evaluation.QualityEntry;
import java.util.List;

/**
 * Расчёт команд по проверенным записям. Позволяет подменить расчёт в тестах.
 */
@FunctionalInterface
public interface ReportCalculator {

    /**
     * Считает команды. Порядок результата совпадает с порядком команд во входе.
     */
    List<QualityEntry> calculate(List<PeriodRecord> records);
}
