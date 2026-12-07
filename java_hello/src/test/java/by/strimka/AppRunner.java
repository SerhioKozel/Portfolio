package by.strimka;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/**
 * Запуск App.run с защитой от зависания. Класс лежит в пакете by.strimka, чтобы видеть package-private App.run,
 * а продакшен-код при этом не меняется.
 * App.run выполняется в отдельном потоке и прерывается по таймауту, если зависнет.
 * Прерывание не останавливает код, который не проверяет флаг прерывания.
 */
final class AppRunner {

    private AppRunner() {
    }

    static int run(String[] args) {
        return assertTimeoutPreemptively(HANG_GUARD, () -> App.run(args));
    }

    static int run(String[] args, by.strimka.report.ReportCalculator calculator) {
        return assertTimeoutPreemptively(HANG_GUARD, () -> App.run(args, calculator));
    }
}
