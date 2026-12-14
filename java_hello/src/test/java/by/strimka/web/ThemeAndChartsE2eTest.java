package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.E2E_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.TestUsers;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.ColorScheme;
import com.microsoft.playwright.options.FilePayload;
import com.microsoft.playwright.options.ReducedMotion;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ThemeAndChartsE2eTest extends PostgresIntegrationTest {

    private static final String PASSWORD = "password1";
    private static final Path VALID_CSV = Path.of("samples", "valid", "all-metrics-passed.csv");

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int port;

    @BeforeAll
    static void launchBrowser() {
        playwright = Playwright.create(new Playwright.CreateOptions()
                .setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setChannel("chromium")
                .setHeadless(true));
    }

    @AfterAll
    static void closeBrowser() {
        browser.close();
        playwright.close();
    }

    @Test
    @DisplayName("Тема переключается и сохраняется после перезагрузки")
    void themeTogglePersists() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                final List<String> errors = collectErrors(page);
                String username = register(context, TestUsers.unique("thm_"));
                login(page, username, PASSWORD);
                page.waitForURL(url -> url.contains("/app"));
                page.waitForSelector("html[data-theme-ready='true']");

                String initial = theme(page);
                page.click("[data-theme-toggle]");
                String toggled = other(initial);
                page.waitForFunction("document.documentElement.dataset.theme === '" + toggled + "'");
                assertEquals(toggled, theme(page));

                page.reload();
                page.waitForSelector("html[data-theme-ready='true']");
                assertEquals(toggled, theme(page));
                assertTrue(errors.isEmpty(), () -> "ошибки консоли: " + errors);
            }
        });
    }

    @Test
    @DisplayName("Первый визит при системной тёмной теме открывается без вспышки светлой")
    void systemDarkThemeOnFirstVisit() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext(
                    new Browser.NewContextOptions().setColorScheme(ColorScheme.DARK))) {
                Page page = context.newPage();
                page.navigate(baseUrl() + "/login");
                page.waitForSelector("html[data-theme-ready='true']");

                assertEquals("dark", theme(page));
            }
        });
    }

    @Test
    @DisplayName("Дашборд рисует четыре графика и перерисовывает их при смене темы")
    void dashboardDrawsChartsAndRedrawsOnThemeChange() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                final List<String> errors = collectErrors(page);
                String username = register(context, TestUsers.unique("cht_"));
                login(page, username, PASSWORD);
                page.waitForURL(url -> url.contains("/app"));
                uploadCsv(page);

                page.waitForSelector("[data-chart='monthly-trend'][data-chart-state='ready']");
                page.waitForFunction(
                        "document.querySelectorAll('[data-chart][data-chart-state=\"ready\"]')"
                                + ".length === 4");
                assertEquals(4, page.locator("[data-chart] canvas").count());
                assertEquals("ready", page.getAttribute("[data-chart='team-comparison']", "data-chart-state"));

                String toggled = other(theme(page));
                page.click("[data-theme-toggle]");
                page.waitForFunction("document.documentElement.dataset.theme === '" + toggled + "'");
                page.waitForFunction(
                        "Array.from(document.querySelectorAll('[data-chart]'))"
                                + ".every((element) => element.dataset.chartTheme === '" + toggled + "')");
                assertEquals(4, page.locator("[data-chart] canvas").count());
                assertTrue(errors.isEmpty(), () -> "ошибки консоли: " + errors);
            }
        });
    }

    @Test
    @DisplayName("Страница команды рисует графики, таблицу и работает при reduced motion")
    void teamPageDrawsChartsWithReducedMotion() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext(
                    new Browser.NewContextOptions().setReducedMotion(ReducedMotion.REDUCE))) {
                Page page = context.newPage();
                final List<String> errors = collectErrors(page);
                String username = register(context, TestUsers.unique("rmt_"));
                login(page, username, PASSWORD);
                page.waitForURL(url -> url.contains("/app"));
                uploadCsv(page);

                page.click("a:has-text('Payments')");
                page.waitForURL(url -> url.contains("/app/teams/"));
                page.waitForSelector("table.month");
                page.waitForFunction(
                        "document.querySelectorAll('[data-chart][data-chart-state=\"ready\"]')"
                                + ".length === 2");
                assertEquals(2, page.locator("[data-chart] canvas").count());
                assertEquals(Boolean.TRUE,
                        page.evaluate("matchMedia('(prefers-reduced-motion: reduce)').matches"));
                assertTrue(page.content().contains("Точные значения метрик"));
                assertTrue(errors.isEmpty(), () -> "ошибки консоли: " + errors);
            }
        });
    }

    @Test
    @DisplayName("Слишком большой файл не отправляется и показывает сообщение")
    void tooLargeFileStaysOnDashboard() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                String username = register(context, TestUsers.unique("big_"));
                login(page, username, PASSWORD);
                page.waitForURL(url -> url.contains("/app"));

                byte[] tooLarge = new byte[10 * 1024 * 1024 + 1];
                page.setInputFiles("input[name='file']",
                        new FilePayload("big.csv", "text/csv", tooLarge));
                page.click("button:has-text('Рассчитать')");

                page.waitForSelector("#upload-error:not([hidden])");
                assertTrue(page.textContent("#upload-error").contains("больше 10 МБ"));
                assertTrue(page.url().contains("/app"));
                assertEquals("Рассчитать", page.textContent("[data-upload-submit]").trim());
                assertTrue(page.isEnabled("[data-upload-submit]"));
            }
        });
    }

    private void uploadCsv(Page page) {
        page.setInputFiles("input[name='file']", VALID_CSV);
        page.click("button:has-text('Рассчитать')");
        page.waitForURL(url -> url.contains("/app"));
        page.waitForSelector("a:has-text('Payments')");
    }

    private static String theme(Page page) {
        return page.getAttribute("html", "data-theme");
    }

    private static String other(String theme) {
        return "dark".equals(theme) ? "light" : "dark";
    }

    private static List<String> collectErrors(Page page) {
        List<String> errors = new CopyOnWriteArrayList<>();
        page.onConsoleMessage(message -> {
            if ("error".equals(message.type()) && !isIgnorable(message.text())) {
                errors.add(message.text());
            }
        });
        page.onPageError(error -> {
            if (!isIgnorable(error)) {
                errors.add(error);
            }
        });
        return errors;
    }

    /**
     * Служебные сообщения браузера, не связанные с работой страницы: запрос иконки
     * и прерывание кросс-документного перехода под нагрузкой параллельных тестов.
     */
    private static boolean isIgnorable(String message) {
        return message.contains("favicon")
                || message.contains("Transition was aborted because of invalid state");
    }

    private String register(BrowserContext context, String username) {
        Page page = context.newPage();
        page.navigate(baseUrl() + "/register");
        page.fill("input[name='username']", username);
        page.fill("input[name='password']", PASSWORD);
        page.fill("input[name='confirmation']", PASSWORD);
        page.click("button:has-text('Создать учётную запись')");
        page.waitForURL(url -> url.contains("/login"));
        page.close();
        return username;
    }

    private void login(Page page, String username, String password) {
        page.navigate(baseUrl() + "/login");
        page.fill("input[name='username']", username);
        page.fill("input[name='password']", password);
        page.click("button:has-text('Войти')");
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }
}
