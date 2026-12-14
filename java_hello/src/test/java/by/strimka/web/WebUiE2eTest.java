package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.E2E_GUARD;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.TestUsers;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebUiE2eTest extends PostgresIntegrationTest {

    private static final String PASSWORD = "password1";
    private static final Path VALID_CSV = Path.of("samples", "valid", "all-metrics-passed.csv");
    private static final Path INVALID_CSV = Path.of("samples", "invalid", "comma-decimal.csv");

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    private int port;

    @BeforeAll
    static void launchBrowser() {
        // Браузер ставится заранее командой CLI; без этого флага Playwright при создании
        // пытается скачать все браузеры и может зависнуть на медленной сети.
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
    @DisplayName("Регистрация, вход и отчёт по CSV в браузере")
    void registerLoginAndReport() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                String username = register(context, TestUsers.unique("ui_"));
                login(page, username, PASSWORD);
                page.waitForURL(url -> url.contains("/app"));

                page.setInputFiles("input[name='file']", VALID_CSV);
                page.click("button:has-text('Рассчитать')");
                page.waitForURL(url -> url.contains("/app"));
                page.waitForSelector("a:has-text('Payments')");
                assertTrue(page.content().contains("Данные сохранены"));
                assertFalse(page.content().contains("<table class=\"month\""));

                page.click("a:has-text('Payments')");
                page.waitForURL(url -> url.contains("/app/teams/"));
                page.waitForSelector("table.month");
                assertTrue(page.content().contains("Точные значения метрик"));
                assertTrue(page.content().contains("PROD_BUGS_SHARE"));
            }
        });
    }

    @Test
    @DisplayName("Неверный пароль показывает ошибку входа")
    void wrongPasswordShowsError() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                String username = register(context, TestUsers.unique("bad_"));
                login(page, username, "wrong-password");
                page.waitForSelector("text=Неверное имя пользователя или пароль");
                assertTrue(page.url().contains("/login"));
            }
        });
    }

    @Test
    @DisplayName("Гость не попадает в кабинет без входа")
    void guestIsRedirectedToLogin() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                page.navigate(baseUrl() + "/app");
                page.waitForURL(url -> url.contains("/login"));
                assertTrue(page.url().contains("/login"));
            }
        });
    }

    @Test
    @DisplayName("Некорректный CSV показывает ошибки входа на странице")
    void invalidCsvShowsErrors() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                String username = register(context, TestUsers.unique("inv_"));
                login(page, username, PASSWORD);
                page.waitForURL(url -> url.contains("/app"));

                page.setInputFiles("input[name='file']", INVALID_CSV);
                page.click("button:has-text('Рассчитать')");
                page.waitForSelector("text=Ошибки входа");
                assertTrue(page.content().contains("входные данные отклонены"));
            }
        });
    }

    @Test
    @DisplayName("Выпуск и отзыв API-токена в браузере")
    void issueAndRevokeApiToken() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                String username = register(context, TestUsers.unique("tok_"));
                login(page, username, PASSWORD);
                page.waitForURL(url -> url.contains("/app"));

                page.click("a:has-text('API-токены')");
                page.waitForURL(url -> url.contains("/app/tokens"));
                page.fill("input[name='name']", "CI");
                page.click("button:has-text('Выпустить')");
                page.waitForSelector(".token-value");
                String token = page.textContent(".token-value").trim();
                assertTrue(token.startsWith("mtr_"));
                assertTrue(page.content().contains("показывается только один раз"));

                page.reload();
                page.waitForSelector("td:has-text('CI')");
                assertFalse(page.content().contains(token));

                page.click("button:has-text('Отозвать')");
                page.waitForSelector(".badge:has-text('отозван')");
            }
        });
    }

    @Test
    @DisplayName("Гость не попадает на страницу API-токенов")
    void guestCannotAccessTokens() {
        assertTimeoutPreemptively(E2E_GUARD, () -> {
            try (BrowserContext context = browser.newContext()) {
                Page page = context.newPage();
                page.navigate(baseUrl() + "/app/tokens");
                page.waitForURL(url -> url.contains("/login"));
                assertTrue(page.url().contains("/login"));
            }
        });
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
