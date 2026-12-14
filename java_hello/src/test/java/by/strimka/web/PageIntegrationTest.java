package by.strimka.web;

import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import java.nio.charset.StandardCharsets;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityMvcConfig.class)
class PageIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Кабинет показывает дашборд и форму загрузки")
    void app_showsUploadForm() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/app").with(user("tester")))
                .andExpect(status().isOk())
                .andExpect(view().name("app"))
                .andExpect(content().string(Matchers.containsString("tester")))
                .andExpect(content().string(Matchers.containsString("Дашборд")))
                .andExpect(content().string(Matchers.containsString("enctype=\"multipart/form-data\""))));
    }

    @Test
    @DisplayName("Корректный CSV сохраняет команду и возвращает на дашборд")
    void report_savesTeamAndRedirects() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            mockMvc.perform(multipart("/app/reports").file(csvFile(csv(VALID_ROW))).with(csrf()).with(user("tester")))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/app"))
                    .andExpect(flash().attributeExists("notice"));

            mockMvc.perform(get("/app").with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(content().string(Matchers.containsString("Payments")))
                    .andExpect(content().string(Matchers.not(Matchers.containsString("<table class=\"month\""))));
        });
    }

    @Test
    @DisplayName("Пустой файл показывает ошибку входа без отчёта")
    void report_showsError_forEmptyFile() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/app/reports").file(csvFile("")).with(csrf()).with(user("tester")))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("app"))
                .andExpect(content().string(Matchers.containsString("Ошибки входа")))
                .andExpect(content().string(Matchers.containsString("входные данные отклонены")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("<table class=\"month\"")))));
    }

    @Test
    @DisplayName("Отсутствие файла показывает сообщение вместо JSON")
    void report_showsMessage_whenFileMissing() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/app/reports").with(csrf()).with(user("tester")))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("app"))
                .andExpect(content().string(Matchers.containsString("выберите файл CSV")))
                .andExpect(content().string(Matchers.containsString("Дашборд"))));
    }

    private static MockMultipartFile csvFile(String text) {
        return new MockMultipartFile("file", "data.csv", "text/csv", text.getBytes(StandardCharsets.UTF_8));
    }
}
