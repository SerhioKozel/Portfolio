package by.strimka.web;

import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityMvcConfig.class)
class ReportApiIntegrationTest extends PostgresIntegrationTest {

    // Строка с запятой в числе: ошибка строки, команда Broken исключается.
    private static final String BROKEN_ROW = "9;2026;Broken;Тест;BestEfforts;5;100;30;200,5;1000;50;40;1;30";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Корректный CSV возвращает 200 и полный отчёт")
    void create_returnsFullReport() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports").file(csvFile(csv(VALID_ROW))).with(csrf()).with(user("tester")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.report.entries[0].team.name").value("Payments"))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(jsonPath("$.excludedTeams").isEmpty()));
    }

    @Test
    @DisplayName("Ошибка одной команды возвращает 200 с частичным отчётом")
    void create_returnsPartialReport() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports")
                        .file(csvFile(csv(BROKEN_ROW, VALID_ROW))).with(csrf()).with(user("tester")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.report.entries.length()").value(1))
                .andExpect(jsonPath("$.report.entries[0].team.name").value("Payments"))
                .andExpect(jsonPath("$.errors[0].line").value(2))
                .andExpect(jsonPath("$.excludedTeams[0]").value("Broken")));
    }

    @Test
    @DisplayName("Отсутствие части file возвращает 400 в формате problem+json")
    void create_returnsBadRequest_whenFilePartMissing() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports").with(csrf()).with(user("tester")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[0].message").value("часть file обязательна")));
    }

    @Test
    @DisplayName("Пустой файл возвращает 400 без отчёта")
    void create_returnsBadRequest_forEmptyFile() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports")
                        .file(new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]))
                        .with(csrf()).with(user("tester")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.report").doesNotExist())
                .andExpect(jsonPath("$.errors[0].message").value("файл пуст")));
    }

    @Test
    @DisplayName("Файл не в UTF-8 возвращает 400 с ошибкой кодировки")
    void create_returnsBadRequest_forBrokenEncoding() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports").file(new MockMultipartFile("file", "bad.csv",
                        "text/csv", new byte[] {(byte) 0xFF, 0x41})).with(csrf()).with(user("tester")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("файл не в кодировке UTF-8")));
    }

    @Test
    @DisplayName("Неизвестная колонка возвращает 400")
    void create_returnsBadRequest_forUnknownColumn() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports")
                        .file(csvFile("month;year;oops\n9;2026;x\n")).with(csrf()).with(user("tester")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("неизвестная колонка «oops»")));
    }

    @Test
    @DisplayName("Когда нет оцениваемых команд, возвращается 400")
    void create_returnsBadRequest_whenNoTeamCanBeEvaluated() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports").file(csvFile(csv(BROKEN_ROW))).with(csrf()).with(user("tester")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.report").doesNotExist()));
    }

    @Test
    @DisplayName("Неверный Content-Type сохраняет стандартный код 415")
    void create_returnsUnsupportedMediaType_forJson() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(post("/api/v1/reports").with(csrf()).with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)));
    }

    @Test
    @DisplayName("OpenAPI описывает операцию расчёта, часть file и ответы ошибок")
    void apiDocs_describesReportOperation() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andReturn();
            JsonNode document = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertFalse(document.at("/info/title").asText().isEmpty());
            assertFalse(document.at("/info/version").asText().isEmpty());
            assertFalse(document.at("/info/description").asText().isEmpty());
            JsonNode operation = document.at("/paths/~1api~1v1~1reports/post");
            assertFalse(operation.isMissingNode());
            assertEquals("file", operation.at("/requestBody/content/multipart~1form-data/schema/required/0").asText());
            assertTrue(operation.at("/responses/200").isObject());
            assertTrue(operation.at("/responses/400").isObject());
            assertTrue(operation.at("/responses/413").isObject());
            assertTrue(operation.at("/responses/500").isObject());
        });
    }

    @Test
    @DisplayName("Swagger UI доступен без авторизации")
    void swaggerUi_isAvailable() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            mockMvc.perform(get("/swagger-ui.html"))
                    .andExpect(status().is3xxRedirection());
            mockMvc.perform(get("/swagger-ui/index.html"))
                    .andExpect(status().isOk());
        });
    }

    private static MockMultipartFile csvFile(String text) {
        return new MockMultipartFile("file", "data.csv", "text/csv", text.getBytes(StandardCharsets.UTF_8));
    }
}
