package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.SERVER_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.helpers.TestUsers;
import by.strimka.web.service.UserAccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@Tag("integration")
@SpringBootTest(properties = {
        "app.security.rate-limit.login.max-requests=2",
        "app.security.rate-limit.register.max-requests=2"
})
@AutoConfigureMockMvc
@Import(SecurityMvcConfig.class)
@ActiveProfiles("dev")
class AuthRateLimitIntegrationTest extends PostgresIntegrationTest {

    private static final String FIRST_ADDRESS = "198.51.100.30";
    private static final String SECOND_ADDRESS = "198.51.100.31";
    private static final String REGISTER_ADDRESS = "198.51.100.32";
    private static final String VALID_ADDRESS = "198.51.100.33";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountService userAccountService;

    @Autowired
    private Environment environment;

    @Test
    @DisplayName("Третья попытка входа с одного адреса получает 429")
    void login_blocksAfterLimit() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            for (int attempt = 0; attempt < 2; attempt++) {
                mockMvc.perform(post("/login").with(csrf()).with(remoteAddress(FIRST_ADDRESS))
                                .param("username", "nobody")
                                .param("password", "wrong-password"))
                        .andExpect(status().is3xxRedirection())
                        .andExpect(redirectedUrl("/login?error"));
            }
            mockMvc.perform(post("/login").with(csrf()).with(remoteAddress(FIRST_ADDRESS))
                            .param("username", "nobody")
                            .param("password", "wrong-password"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"));
        });
    }

    @Test
    @DisplayName("Третья попытка регистрации с одного адреса получает 429")
    void register_blocksAfterLimit() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            for (int attempt = 0; attempt < 2; attempt++) {
                mockMvc.perform(post("/register").with(csrf()).with(remoteAddress(REGISTER_ADDRESS))
                                .param("username", TestUsers.unique("limit_"))
                                .param("password", "short")
                                .param("confirmation", "short"))
                        .andExpect(status().isBadRequest());
            }
            mockMvc.perform(post("/register").with(csrf()).with(remoteAddress(REGISTER_ADDRESS))
                            .param("username", TestUsers.unique("limit_"))
                            .param("password", "short")
                            .param("confirmation", "short"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"));
        });
    }

    @Test
    @DisplayName("Другой адрес продолжает входить после блокировки первого")
    void otherAddress_isIndependent() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            for (int attempt = 0; attempt < 2; attempt++) {
                mockMvc.perform(post("/login").with(csrf()).with(remoteAddress(SECOND_ADDRESS))
                                .param("username", "nobody")
                                .param("password", "wrong-password"))
                        .andExpect(status().is3xxRedirection());
            }
            mockMvc.perform(post("/login").with(csrf()).with(remoteAddress(VALID_ADDRESS))
                            .param("username", "nobody")
                            .param("password", "wrong-password"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login?error"));
        });
    }

    @Test
    @DisplayName("Успешный вход до лимита открывает кабинет")
    void validLogin_withinLimit_opensApp() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            String username = TestUsers.unique("limit_ok_");
            userAccountService.register(username, null, "password1");
            mockMvc.perform(post("/login").with(csrf()).with(remoteAddress(VALID_ADDRESS))
                            .param("username", username)
                            .param("password", "password1"))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/app"));
        });
    }

    @Test
    @DisplayName("Просмотр формы входа не ограничивается")
    void getLogin_isNotLimited() {
        assertTimeoutPreemptively(SERVER_GUARD, () -> {
            for (int attempt = 0; attempt < 3; attempt++) {
                mockMvc.perform(get("/login").with(remoteAddress(FIRST_ADDRESS)))
                        .andExpect(status().isOk());
            }
        });
    }

    @Test
    @DisplayName("В профиле dev cookie сессии работает без HTTPS")
    void devProfile_cookieIsNotSecure() {
        assertFalse(environment.getProperty("server.servlet.session.cookie.secure", Boolean.class));
        assertEquals("dev", String.join(",", environment.getActiveProfiles()));
    }

    private static RequestPostProcessor remoteAddress(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }
}
