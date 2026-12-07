package by.strimka;

import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestFiles.copyTo;
import static by.strimka.helpers.TestFiles.readJson;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.MultipartBody;
import by.strimka.web.WebApplication;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@Tag("e2e")
@SpringBootTest(classes = WebApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReportApiEndToEndTest {

    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String ALPHA_ROW = "9;2026;Alpha;Тест;BestEfforts;5;100;30;200;1000;50;40;1;30";
    private static final String BETA_ROW = "9;2026;Beta;Тест;BestEfforts;5;100;30;200;1000;50;40;1;30";

    @LocalServerPort
    private int port;

    @TempDir
    private Path tempDir;

    @Test
    @DisplayName("REST-отчёт совпадает с JSON-отчётом CLI для одного CSV")
    void create_matchesCliReport() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            Path input = copyTo(Path.of("samples/valid/all-metrics-passed.csv"), tempDir);
            assertEquals(0, AppRunner.run(new String[] {input.toString()}));
            JsonNode cli = readJson(tempDir.resolve("all-metrics-passed-report.json"));

            HttpResponse<String> response = send(MultipartBody.singleFile("file",
                    input.getFileName().toString(), Files.readAllBytes(input)));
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
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            MultipartBody alpha = MultipartBody.singleFile("file", "alpha.csv",
                    csv(ALPHA_ROW).getBytes(StandardCharsets.UTF_8));
            MultipartBody beta = MultipartBody.singleFile("file", "beta.csv",
                    csv(BETA_ROW).getBytes(StandardCharsets.UTF_8));

            CompletableFuture<HttpResponse<String>> first = CLIENT.sendAsync(request(alpha),
                    HttpResponse.BodyHandlers.ofString());
            CompletableFuture<HttpResponse<String>> second = CLIENT.sendAsync(request(beta),
                    HttpResponse.BodyHandlers.ofString());
            CompletableFuture.allOf(first, second).get(HANG_GUARD.toSeconds(), TimeUnit.SECONDS);

            JsonNode firstReport = MAPPER.readTree(first.join().body());
            JsonNode secondReport = MAPPER.readTree(second.join().body());
            assertEquals("Alpha", firstReport.at("/report/entries/0/team/name").asText());
            assertEquals("Beta", secondReport.at("/report/entries/0/team/name").asText());
            assertEquals(1, firstReport.at("/report/entries").size());
            assertEquals(1, secondReport.at("/report/entries").size());
        });
    }

    private HttpRequest request(MultipartBody body) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/reports"))
                .header("Content-Type", body.contentType())
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.content()))
                .build();
    }

    private HttpResponse<String> send(MultipartBody body) throws IOException, InterruptedException {
        return CLIENT.send(request(body), HttpResponse.BodyHandlers.ofString());
    }
}
