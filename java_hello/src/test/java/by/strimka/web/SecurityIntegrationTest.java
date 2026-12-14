package by.strimka.web;

import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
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

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityMvcConfig.class)
class SecurityIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Гость перенаправляется со страницы кабинета на вход")
    void app_redirectsGuestToLogin() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/app"))
                .andDo(print())
                .andExpect(status().is3xxRedirection())
                .andExpect(result -> {
                    String location = result.getResponse().getRedirectedUrl();
                    if (location == null || !location.contains("/login")) {
                        throw new AssertionError("ожидался редирект на /login, получено: " + location);
                    }
                }));
    }

    @Test
    @DisplayName("Страница входа доступна без авторизации")
    void login_isPublic() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML)));
    }

    @Test
    @DisplayName("Проверка доступности открыта без авторизации")
    void health_isPublic() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/api/v1/health"))
                .andExpect(status().isOk()));
    }

    @Test
    @DisplayName("OpenAPI и Swagger UI открыты без авторизации")
    void apiDocs_arePublic() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
            mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        });
    }

    @Test
    @DisplayName("Расчёт без авторизации возвращает 401 ProblemDetail")
    void report_returnsUnauthorized_forGuest() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports").file(csvFile()).with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)));
    }

    @Test
    @DisplayName("Расчёт без CSRF-токена возвращает 403 ProblemDetail")
    void report_returnsForbidden_withoutCsrf() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(multipart("/api/v1/reports").file(csvFile()).with(user("tester")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)));
    }

    @Test
    @DisplayName("Страница кабинета доступна аутентифицированному пользователю")
    void app_isAccessible_forAuthenticatedUser() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/app").with(user("tester")))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("tester"))));
    }

    private static MockMultipartFile csvFile() {
        return new MockMultipartFile("file", "data.csv", "text/csv",
                csv(VALID_ROW).getBytes(StandardCharsets.UTF_8));
    }
}
