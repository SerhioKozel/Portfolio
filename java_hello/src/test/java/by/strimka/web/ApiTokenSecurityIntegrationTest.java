package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.helpers.TestUsers;
import by.strimka.storage.ApiTokenRepository;
import by.strimka.storage.UserRepository;
import by.strimka.web.dto.ApiTokenCreateRequest;
import by.strimka.web.dto.ApiTokenCreatedResponse;
import by.strimka.web.security.ApiTokenGenerator;
import by.strimka.web.service.ApiTokenService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityMvcConfig.class)
class ApiTokenSecurityIntegrationTest extends PostgresIntegrationTest {

    private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApiTokenService tokenService;

    @Autowired
    private ApiTokenRepository tokenRepository;

    @Autowired
    private ApiTokenGenerator generator;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("Валидный Bearer-токен читает API без сессии")
    void validBearer_readsWithoutSession() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String token = createToken();

            mockMvc.perform(get("/api/v1/teams")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());
        });
    }

    @Test
    @DisplayName("Валидный Bearer-токен изменяет API без CSRF")
    void validBearer_writesWithoutCsrf() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String token = createToken();
            String name = uniqueTeam();

            mockMvc.perform(post("/api/v1/teams")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(teamJson(name)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.name").value(name));
        });
    }

    @Test
    @DisplayName("Недействительный Bearer-токен даёт 401 даже при наличии сессии")
    void invalidBearer_doesNotFallBackToSession() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/api/v1/teams")
                        .with(user("tester"))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer mtr_unknown"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM)));
    }

    @Test
    @DisplayName("Истёкший и отозванный токен дают 401")
    void expiredAndRevokedTokens_areRejected() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long userId = createUser();
            String expired = "mtr_expired" + UUID.randomUUID().toString().replace("-", "");
            tokenRepository.insert(userId, "expired", generator.hash(expired),
                    expired.substring(0, 12), Instant.now().minusSeconds(60));
            ApiTokenCreatedResponse created = tokenService.create(userId,
                    new ApiTokenCreateRequest("revoked", null));
            tokenService.revoke(userId, created.id());

            mockMvc.perform(get("/api/v1/teams")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
            mockMvc.perform(get("/api/v1/teams")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + created.token()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
        });
    }

    @Test
    @DisplayName("Запрос без сессии и без токена получает 401 ProblemDetail")
    void missingCredentials_areRejected() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/api/v1/teams"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM)));
    }

    @Test
    @DisplayName("Bearer-токен не даёт доступа к управлению токенами")
    void bearer_cannotManageTokens() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String token = createToken();

            mockMvc.perform(get("/api/v1/tokens")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
        });
    }

    @Test
    @DisplayName("Сессионный запрос без CSRF по-прежнему получает 403")
    void sessionWithoutCsrf_isForbidden() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(post("/api/v1/teams")
                        .with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(teamJson(uniqueTeam())))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM)));
    }

    private String createToken() {
        return tokenService.create(createUser(), new ApiTokenCreateRequest("CLI", null)).token();
    }

    private long createUser() {
        String username = TestUsers.unique("tok_");
        userRepository.insert(username, username + "@example.com", "{bcrypt}hash");
        return userRepository.findByUsername(username).orElseThrow().id();
    }

    private static String uniqueTeam() {
        return "team_" + UUID.randomUUID();
    }

    private static String teamJson(String name) {
        return "{\"name\":\"" + name + "\",\"purpose\":\"Платежи\",\"criticality\":\"BestEfforts\"}";
    }
}
