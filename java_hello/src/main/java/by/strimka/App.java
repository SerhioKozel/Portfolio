package by.strimka;

import by.strimka.domain.PeriodRecord;
import by.strimka.evaluation.QualityEntry;
import by.strimka.evaluation.TeamEvaluator;
import by.strimka.input.CsvReadError;
import by.strimka.output.ConsoleRenderer;
import by.strimka.output.ReportJsonWriter;
import by.strimka.report.ReportCalculator;
import by.strimka.report.ReportPipeline;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Точка входа логики приложения: читает CSV, проверяет, считает метрики,
 * выводит отчёт и пишет JSON. Возвращает код выхода, а не вызывает System.exit,
 * поэтому логику можно вызывать из тестов без завершения JVM.
 */
public final class App {

    // Логгер нужен для внутренних ошибок проверки и записи отчёта. Остальной вывод идёт через ConsoleRenderer.
    private static final Logger log = LogManager.getLogger(App.class);

    // Коды возврата: 0 — отчёт создан, все команды оценены и выполнили требования;
    // 1 — отчёта нет: ошибка файла или ни одной команды, которую можно оценить;
    // 2 — отчёт создан, но есть невыполнившие, не оценённые или исключённые команды;
    // 3 — не удалось записать JSON-отчёт; 4 — внутренняя ошибка расчёта.
    private static final int EXIT_PASSED = 0;
    private static final int EXIT_FAILED = 2;
    private static final int EXIT_INVALID_INPUT = 1;
    private static final int EXIT_WRITE_ERROR = 3;
    private static final int EXIT_INTERNAL_ERROR = 4;

    private App() {
    }

    /**
     * Обрабатывает один входной файл и возвращает код выхода.
     * Порядок: аргументы → существование файла → чтение и разбор → валидация →
     * расчёт → вывод в консоль → запись JSON. Ошибка входа прерывает обработку:
     * последующие действия не выполняются.
     */
    static int run(String[] args) {
        // Экземпляр создаётся на один запуск и закрывается при выходе, даже если вход оказался ошибочным.
        try (TeamEvaluator evaluator = new TeamEvaluator()) {
            return run(args, evaluator::evaluateAll);
        }
    }

    /**
     * То же, что {@link #run(String[])}, но расчёт передаётся снаружи. Нужно тестам, чтобы
     * воспроизвести внутреннюю ошибку, которую валидный CSV вызвать не может.
     */
    static int run(String[] args, ReportCalculator calculator) {
        if (args.length != 1) {
            return invalidInput("ожидается один аргумент: путь к CSV-файлу, получено " + args.length);
        }
        Path input;
        try {
            input = Path.of(args[0]);
        } catch (InvalidPathException exception) {
            return invalidInput("некорректный путь к файлу: " + args[0]);
        }
        // Проверяем существование заранее, чтобы сообщить о проблеме понятным текстом.
        if (!Files.isRegularFile(input)) {
            return invalidInput("файл не найден: " + input);
        }

        ReportPipeline.Result result;
        try (InputStream stream = Files.newInputStream(input)) {
            result = ReportPipeline.process(stream, calculator);
        } catch (RuntimeException exception) {
            // Данные уже прошли валидацию, поэтому любое исключение здесь — дефект или сбой среды.
            log.error("внутренняя ошибка расчёта", exception);
            return EXIT_INTERNAL_ERROR;
        } catch (IOException exception) {
            return invalidInput("файл не читается: " + input);
        }

        if (result instanceof ReportPipeline.Result.Rejected rejected) {
            ConsoleRenderer.printErrors(rejected.errors());
            return EXIT_INVALID_INPUT;
        }

        ReportPipeline.Result.Calculated calculated = (ReportPipeline.Result.Calculated) result;
        ConsoleRenderer.printReport(calculated.report());
        if (!calculated.errors().isEmpty()) {
            ConsoleRenderer.printPartialErrors(calculated.errors(), calculated.excludedTeams());
        }

        // JSON кладётся рядом со входным файлом. Ошибка записи имеет собственный код возврата,
        // потому что результат к этому моменту уже выведен в консоль.
        Path reportPath = ReportJsonWriter.reportPath(input);
        try {
            ReportJsonWriter.write(calculated.report(), reportPath);
        } catch (IOException exception) {
            log.error("не удалось записать отчёт «" + reportPath + "»: " + exception.getMessage());
            return EXIT_WRITE_ERROR;
        }

        // Код 0 только если нет ошибок и все команды выполнили требования. Любая ошибка строки
        // или невыполнение (включая неоценённые команды) дают код 2.
        boolean allPassed = calculated.report().entries().stream()
                .allMatch(entry -> "PASSED".equals(entry.result().verdict()));
        return allPassed && calculated.errors().isEmpty() ? EXIT_PASSED : EXIT_FAILED;
    }

    /**
     * Единая точка для ошибок, связанных со входом (аргументы, файл, кодировка).
     * Сообщение выводится в том же формате, что и ошибки CSV, с номером строки 0 (уровень файла).
     */
    private static int invalidInput(String message) {
        ConsoleRenderer.printErrors(List.of(new CsvReadError(0, null, message)));
        return EXIT_INVALID_INPUT;
    }
}
