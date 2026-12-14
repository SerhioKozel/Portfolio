package by.strimka.helpers;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * HTTP-сессия для e2e-тестов: хранит cookie, проходит регистрацию и вход через формы
 * и передаёт CSRF-токен, как это делает браузер.
 */
public final class WebSession {

    private static final Pattern CSRF_TOKEN = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"");

    private final HttpClient client;
    private final String baseUrl;

    /**
     * Создаёт сессию для приложения на указанном порту.
     */
    public WebSession(int port) {
        CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        this.client = HttpClient.newBuilder()
                .cookieHandler(cookies)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        this.baseUrl = "http://localhost:" + port;
    }

    /**
     * Регистрирует пользователя и выполняет вход, возвращая готовую сессию.
     */
    public static WebSession registeredAndLoggedIn(int port, String username, String password)
            throws IOException, InterruptedException {
        final WebSession session = new WebSession(port);
        Map<String, String> registration = new LinkedHashMap<>();
        registration.put("username", username);
        registration.put("email", "");
        registration.put("password", password);
        registration.put("confirmation", password);
        session.postForm("/register", registration);
        Map<String, String> login = new LinkedHashMap<>();
        login.put("username", username);
        login.put("password", password);
        session.postForm("/login", login);
        return session;
    }

    /**
     * Выполняет GET-запрос.
     */
    public HttpResponse<String> get(String path) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    /**
     * Отправляет форму с CSRF-токеном, взятым со страницы формы.
     */
    public HttpResponse<String> postForm(String path, Map<String, String> fields)
            throws IOException, InterruptedException {
        String formPage = path.startsWith("/register") ? "/register" : "/login";
        Map<String, String> withToken = new LinkedHashMap<>(fields);
        withToken.put("_csrf", csrfToken(formPage));
        String body = withToken.entrySet().stream()
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    /**
     * Отправляет multipart-запрос с CSRF-токеном в заголовке.
     */
    public HttpResponse<String> postMultipart(String path, String csrfToken, MultipartBody body)
            throws IOException, InterruptedException {
        return client.send(multipartRequest(path, csrfToken, body),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    /**
     * Отправляет multipart-запрос асинхронно: нужен для проверки независимости расчётов.
     */
    public CompletableFuture<HttpResponse<String>> postMultipartAsync(String path, String csrfToken,
            MultipartBody body) {
        return client.sendAsync(multipartRequest(path, csrfToken, body),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpRequest multipartRequest(String path, String csrfToken, MultipartBody body) {
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", body.contentType())
                .header("X-CSRF-TOKEN", csrfToken)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.content()))
                .build();
    }

    /**
     * Читает CSRF-токен со страницы с формой.
     */
    public String csrfToken(String path) throws IOException, InterruptedException {
        String html = get(path).body();
        Matcher matcher = CSRF_TOKEN.matcher(html);
        if (!matcher.find()) {
            throw new IllegalStateException("на странице " + path + " нет CSRF-токена");
        }
        return matcher.group(1);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
