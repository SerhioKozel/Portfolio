package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.helpers.TestUsers;
import by.strimka.storage.UserRepository;
import by.strimka.web.service.UserAccountService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityMvcConfig.class)
class RegistrationIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountService userAccountService;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Страница регистрации содержит форму и CSRF-токен")
    void registerForm_isAvailable() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(view().name("register"))
                .andExpect(content().string(Matchers.containsString("name=\"_csrf\""))));
    }

    @Test
    @DisplayName("Успешная регистрация создаёт пользователя и ведёт на вход")
    void register_createsUser() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = TestUsers.unique("new_");
            mockMvc.perform(post("/register").with(csrf())
                            .param("username", username)
                            .param("email", "qa@example.com")
                            .param("password", "password1")
                            .param("confirmation", "password1"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login?registered"));
            assertTrue(userRepository.findByUsername(username).isPresent());
        });
    }

    @Test
    @DisplayName("Короткий пароль возвращает форму с ошибкой и кодом 400")
    void register_rejectsShortPassword() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(post("/register").with(csrf())
                        .param("username", TestUsers.unique("user_"))
                        .param("password", "short")
                        .param("confirmation", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("register"))
                .andExpect(model().attribute("errors", Matchers.hasKey("password"))));
    }

    @Test
    @DisplayName("Занятое имя возвращает форму с ошибкой и кодом 400")
    void register_rejectsDuplicateUsername() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = TestUsers.unique("dup_");
            userAccountService.register(username, null, "password1");
            mockMvc.perform(post("/register").with(csrf())
                            .param("username", username)
                            .param("password", "password1")
                            .param("confirmation", "password1"))
                    .andExpect(status().isBadRequest())
                    .andExpect(view().name("register"))
                    .andExpect(model().attribute("errors", Matchers.hasKey("username")));
        });
    }

    @Test
    @DisplayName("Верные данные открывают кабинет после входа")
    void login_opensApp() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = TestUsers.unique("login_");
            userAccountService.register(username, null, "password1");
            mockMvc.perform(post("/login").with(csrf())
                            .param("username", username)
                            .param("password", "password1"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/app"));
        });
    }

    @Test
    @DisplayName("Неверный пароль возвращает на страницу входа с ошибкой")
    void login_rejectsWrongPassword() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = TestUsers.unique("bad_");
            userAccountService.register(username, null, "password1");
            mockMvc.perform(post("/login").with(csrf())
                            .param("username", username)
                            .param("password", "wrong-password"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login?error"));
        });
    }

    @Test
    @DisplayName("Выход завершает сессию и ведёт на страницу входа")
    void logout_redirectsToLogin() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(post("/logout").with(csrf()).with(user("tester")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout")));
    }
}
