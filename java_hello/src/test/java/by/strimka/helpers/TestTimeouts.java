package by.strimka.helpers;

import java.time.Duration;

/**
 * Таймауты тестов. Это защита от зависания, а не проверка скорости: тест падает, если работа
 * не завершилась за это время.
 * HANG_GUARD — тесты без внешних ресурсов; SERVER_GUARD — сценарии через живой HTTP-сервер
 * (регистрация и вход дороже одного вызова); E2E_GUARD — браузерные сценарии Playwright.
 */
public final class TestTimeouts {

    public static final Duration HANG_GUARD = Duration.ofSeconds(10);

    /**
     * Защита от зависания сценариев через живой HTTP-сервер: регистрация, вход и несколько
     * запросов занимают заметно больше времени, чем один вызов в процессе.
     */
    public static final Duration SERVER_GUARD = Duration.ofSeconds(30);

    /**
     * Защита от зависания браузерных сценариев: запуск Chromium и полный проход формы
     * заметно дольше обычного unit-теста.
     */
    public static final Duration E2E_GUARD = Duration.ofSeconds(60);

    private TestTimeouts() {
    }
}
