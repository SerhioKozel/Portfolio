package by.strimka.helpers;

import java.time.Duration;

/**
 * Таймауты тестов. Это защита от зависания, а не проверка скорости: тест падает, если работа
 * не завершилась за это время.
 * Обоснование: 10 с примерно в 5 раз больше самого долгого класса в CI (SampleRunTest, 1.82 с).
 * Пересмотреть по логам GitLab CI, если время прогонов заметно изменится.
 */
public final class TestTimeouts {

    public static final Duration HANG_GUARD = Duration.ofSeconds(10);

    private TestTimeouts() {
    }
}
