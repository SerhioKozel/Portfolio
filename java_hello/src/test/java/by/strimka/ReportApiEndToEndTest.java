package by.strimka;

import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestFiles.copyTo;
import static by.strimka.helpers.TestFiles.readJson;
import static by.strimka.helpers.TestTimeouts.SERVER_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.MultipartBody;
import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.TestUsers;
import by.strimka.helpers.WebSession;
import by.strimka.web.WebApplication;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@Tag("e2e")
@SpringBootTest(classes = WebApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReportApiEndToEndTest extends PostgresIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String PASSWORD = "password1";

    private static final String ALPHA_ROW = "9;2026;Alpha;Тест;BestEfforts;5;100;30;200;1000;50;40;1;30";
    private static final String BETA_ROW = "9;2026;Beta;Тест;BestEfforts;5;100;30;200;1000;50;40;1;30";

    @LocalServerPort
    private int port;

    @TempDir
    private Path tempDir;

    private WebSession session;

    @BeforeEach
    void authorize() {
        assertTimeoutPreemptively(SERVER_GUARD, () ->
                session = WebSession.registeredAndLoggedIn(port, TestUsers.unique("api_"), PASSWORD));
    }

    @Test
    @DisplayName("REST-отчёт совпадает с JSON-отчётом CLI для одного CSV")
    void create_matchesCliReport() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            Path input = copyTo(Path.of("samples/valid/all-metrics-passed.csv"), tempDir);
            assertEquals(0, AppRunner.run(new String[] {input.toString()}));
            JsonNode cli = readJson(tempDir.resolve("all-metrics-passed-report.json"));

            HttpResponse<String> response = session.postMultipart("/api/v1/reports", csrfToken(),
                    MultipartBody.singleFile("file", input.getFileName().toString(), Files.readAllBytes(input)));
            assertEquals(200, response.statusCode());
            JsonNode rest = MAPPER.readTree(response.body());
            assertEquals(cli, rest.get("report"));
            assertTrue(rest.get("errors").isEmpty());
            assertTrue(rest.get("excludedTeams").isEmpty());
        });
    }

    @Test
    @DisplayName("Одновременные запросы с разными CSV не разделяют состояние")
    void create_keepsRequestsIndependent() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            MultipartBody alpha = MultipartBody.singleFile("file", "alpha.csv",
                    csv(ALPHA_ROW).getBytes(StandardCharsets.UTF_8));
            MultipartBody beta = MultipartBody.singleFile("file", "beta.csv",
                    csv(BETA_ROW).getBytes(StandardCharsets.UTF_8));
            String token = csrfToken();

            CompletableFuture<HttpResponse<String>> first =
                    session.postMultipartAsync("/api/v1/reports", token, alpha);
            CompletableFuture<HttpResponse<String>> second =
                    session.postMultipartAsync("/api/v1/reports", token, beta);
            CompletableFuture.allOf(first, second).get(SERVER_GUARD.toSeconds(), TimeUnit.SECONDS);

            JsonNode firstReport = MAPPER.readTree(first.join().body());
            JsonNode secondReport = MAPPER.readTree(second.join().body());
            assertEquals("Alpha", firstReport.at("/report/entries/0/team/name").asText());
            assertEquals("Beta", secondReport.at("/report/entries/0/team/name").asText());
            assertEquals(1, firstReport.at("/report/entries").size());
            assertEquals(1, secondReport.at("/report/entries").size());
        });
    }

    private String csrfToken() throws Exception {
        return session.csrfToken("/app");
    }
}
