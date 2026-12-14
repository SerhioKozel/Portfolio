package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.SERVER_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.MultipartBody;
import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.TestUsers;
import by.strimka.helpers.WebSession;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@Tag("e2e")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.servlet.multipart.max-file-size=1KB",
                "spring.servlet.multipart.max-request-size=1KB"
        })
class ReportApiSizeLimitTest extends PostgresIntegrationTest {

    @LocalServerPort
    private int port;

    @Test
    @DisplayName("Файл больше лимита отклоняется с кодом 413 в API и на странице")
    void create_returnsPayloadTooLarge() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            WebSession session = WebSession.registeredAndLoggedIn(port,
                    TestUsers.unique("sz_"), "password1");
            String token = session.csrfToken("/app");
            MultipartBody body = MultipartBody.singleFile("file", "big.csv", new byte[2048]);

            HttpResponse<String> api = session.postMultipart("/api/v1/reports", token, body);
            assertEquals(413, api.statusCode());
            assertTrue(api.headers().firstValue("Content-Type").orElse("")
                    .startsWith("application/problem+json"));

            HttpResponse<String> page = session.postMultipart("/app/reports", token, body);
            assertEquals(413, page.statusCode());
            assertTrue(page.body().contains("размер файла превышает 10 МБ"));
        });
    }
}
