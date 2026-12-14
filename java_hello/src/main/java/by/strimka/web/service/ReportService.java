package by.strimka.web.service;

import by.strimka.report.ReportCalculator;
import by.strimka.report.ReportPipeline;
import by.strimka.web.exception.InvalidCsvDataException;
import java.io.InputStream;
import org.springframework.stereotype.Service;

/**
 * Расчёт отчёта для REST и веб-интерфейса. Использует общий конвейер, чтобы результат
 * совпадал с CLI; сохранение данных выполняет {@link ReportImportService}.
 */
@Service
public class ReportService {

    private final ReportCalculator calculator;

    /**
     * Создаёт сервис с заданным расчётом команд.
     */
    public ReportService(ReportCalculator calculator) {
        this.calculator = calculator;
    }

    /**
     * Считает отчёт по CSV. Ошибка файла или отсутствие оцениваемых команд дают
     * {@link InvalidCsvDataException}; непредвиденная ошибка расчёта пробрасывается наверх.
     */
    public Calculation calculate(InputStream csv) {
        ReportPipeline.Result result = ReportPipeline.process(csv, calculator);
        if (result instanceof ReportPipeline.Result.Rejected rejected) {
            throw new InvalidCsvDataException(rejected.errors());
        }
        ReportPipeline.Result.Calculated calculated = (ReportPipeline.Result.Calculated) result;
        return new Calculation(calculated.report(), calculated.errors(), calculated.excludedTeams(),
                calculated.records());
    }
}
