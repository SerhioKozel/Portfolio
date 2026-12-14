package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.helpers.TestUsers;
import by.strimka.storage.UserRepository;
import by.strimka.web.dto.ApiTokenCreateRequest;
import by.strimka.web.dto.ApiTokenCreatedResponse;
import by.strimka.web.service.ApiTokenService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityMvcConfig.class)
class TokenPageIntegrationTest extends PostgresIntegrationTest {

    private static final String PAGE = "/app/tokens";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApiTokenService tokenService;

    @Test
    @DisplayName("Гость перенаправляется со страницы токенов на вход")
    void guest_redirectsToLogin() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get(PAGE))
                .andExpect(status().is3xxRedirection())
                .andExpect(result -> assertTrue(
                        result.getResponse().getRedirectedUrl().contains("/login"))));
    }

    @Test
    @DisplayName("Страница показывает форму, CSRF-поле и пустой список")
    void page_showsFormAndEmptyList() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();

            mockMvc.perform(get(PAGE).with(user(username)))
                    .andExpect(status().isOk())
                    .andExpect(view().name("tokens"))
                    .andExpect(content().string(containsString("Токенов пока нет")))
                    .andExpect(content().string(containsString("name=\"_csrf\"")));
            mockMvc.perform(get("/app").with(user(username)))
                    .andExpect(content().string(containsString("API-токены")));
        });
    }

    @Test
    @DisplayName("Выпуск редиректит и показывает токен только один раз")
    void create_showsTokenOnce() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();

            MvcResult result = mockMvc.perform(post(PAGE)
                            .param("name", "CLI")
                            .param("ttlDays", "90")
                            .with(csrf()).with(user(username)))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl(PAGE))
                    .andExpect(flash().attributeExists("createdToken"))
                    .andReturn();
            ApiTokenCreatedResponse created =
                    (ApiTokenCreatedResponse) result.getFlashMap().get("createdToken");

            mockMvc.perform(get(PAGE).with(user(username)).flashAttr("createdToken", created))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(created.token())))
                    .andExpect(content().string(containsString("показывается только один раз")));
            mockMvc.perform(get(PAGE).with(user(username)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(not(containsString(created.token()))))
                    .andExpect(content().string(containsString("CLI")));
        });
    }

    @Test
    @DisplayName("Выпуск без CSRF запрещён и не создаёт токен")
    void create_withoutCsrfIsForbidden() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();

            mockMvc.perform(post(PAGE).param("name", "CLI").with(user(username)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get(PAGE).with(user(username)))
                    .andExpect(content().string(containsString("Токенов пока нет")));
        });
    }

    @Test
    @DisplayName("Ошибки выпуска показываются сообщением на странице")
    void create_showsValidationAndConflictErrors() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();

            mockMvc.perform(post(PAGE).param("name", " ")
                            .with(csrf()).with(user(username)))
                    .andExpect(flash().attribute("error", containsString("укажите имя")));
            mockMvc.perform(post(PAGE).param("name", "CLI").param("ttlDays", "0")
                            .with(csrf()).with(user(username)))
                    .andExpect(flash().attribute("error", containsString("срок жизни")));
            mockMvc.perform(post(PAGE).param("name", "CLI")
                            .with(csrf()).with(user(username)))
                    .andExpect(flash().attributeExists("createdToken"));
            mockMvc.perform(post(PAGE).param("name", "CLI")
                            .with(csrf()).with(user(username)))
                    .andExpect(flash().attribute("error", containsString("уже существует")));
        });
    }

    @Test
    @DisplayName("Отзыв помечает токен, неизвестный токен даёт сообщение")
    void revoke_marksTokenAndReportsMissing() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();
            long userId = userRepository.findByUsername(username).orElseThrow().id();
            ApiTokenCreatedResponse created = tokenService.create(userId,
                    new ApiTokenCreateRequest("CLI", null));

            mockMvc.perform(post(PAGE + "/" + created.id() + "/delete")
                            .with(csrf()).with(user(username)))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(flash().attribute("notice", "Токен отозван"));
            mockMvc.perform(get(PAGE).with(user(username)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("отозван")));
            mockMvc.perform(post(PAGE + "/999999/delete")
                            .with(csrf()).with(user(username)))
                    .andExpect(flash().attribute("error", containsString("не найден")));
        });
    }

    private String createUser() {
        String username = TestUsers.unique("page_");
        userRepository.insert(username, username + "@example.com", "{bcrypt}hash");
        return username;
    }
}
