package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.helpers.TestUsers;
import by.strimka.storage.ApiTokenRecord;
import by.strimka.storage.ApiTokenRepository;
import by.strimka.storage.UserRepository;
import by.strimka.web.security.ApiTokenGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.Instant;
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
import org.springframework.test.web.servlet.MvcResult;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityMvcConfig.class)
class ApiTokenApiIntegrationTest extends PostgresIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ApiTokenRepository tokenRepository;

    @Autowired
    private ApiTokenGenerator generator;

    @Test
    @DisplayName("Выпуск возвращает 201, токен один раз и запрещает кэширование")
    void create_returnsTokenOnceWithoutCaching() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();
            final Instant before = Instant.now();

            MvcResult result = mockMvc.perform(post("/api/v1/tokens")
                            .with(csrf()).with(user(username))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(tokenJson("CLI")))
                    .andExpect(status().isCreated())
                    .andExpect(header().string(HttpHeaders.LOCATION,
                            matchesPattern("/api/v1/tokens/\\d+")))
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL,
                            containsString("no-store")))
                    .andExpect(header().string(HttpHeaders.PRAGMA, "no-cache"))
                    .andExpect(jsonPath("$.token", startsWith("mtr_")))
                    .andExpect(jsonPath("$.name").value("CLI"))
                    .andReturn();

            JsonNode created = MAPPER.readTree(result.getResponse().getContentAsString());
            String token = created.get("token").asText();
            assertEquals(token.substring(0, 12), created.get("prefix").asText());

            ApiTokenRecord stored = tokenRepository.findByIdAndUserId(created.get("id").asLong(),
                    userRepository.findByUsername(username).orElseThrow().id()).orElseThrow();
            assertEquals(generator.hash(token), stored.tokenHash());
            assertNotEquals(token, stored.tokenHash());
            assertTrue(stored.expiresAt().isAfter(before.plus(Duration.ofDays(89))));
            assertTrue(stored.expiresAt().isBefore(before.plus(Duration.ofDays(91))));
        });
    }

    @Test
    @DisplayName("Список содержит только метаданные своих токенов")
    void list_returnsOwnMetadataWithoutSecrets() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String owner = createUser();
            String other = createUser();
            createToken(owner, "first");
            createToken(owner, "second");
            createToken(other, "foreign");

            mockMvc.perform(get("/api/v1/tokens").with(user(owner)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].name").value("second"))
                    .andExpect(jsonPath("$[1].name").value("first"))
                    .andExpect(jsonPath("$[0].prefix").isString())
                    .andExpect(jsonPath("$[0].expiresAt").exists())
                    .andExpect(jsonPath("$[0].token").doesNotExist())
                    .andExpect(jsonPath("$[0].tokenHash").doesNotExist());
        });
    }

    @Test
    @DisplayName("Повторное имя токена даёт 409")
    void create_rejectsDuplicateName() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();
            createToken(username, "CLI");

            mockMvc.perform(post("/api/v1/tokens")
                            .with(csrf()).with(user(username))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(tokenJson("CLI")))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
        });
    }

    @Test
    @DisplayName("Некорректные имя и срок жизни отклоняются с 400")
    void create_validatesInput() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();

            mockMvc.perform(post("/api/v1/tokens")
                            .with(csrf()).with(user(username))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\" \",\"ttlDays\":90}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("name"));
            mockMvc.perform(post("/api/v1/tokens")
                            .with(csrf()).with(user(username))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"CLI\",\"ttlDays\":0}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("ttlDays"));
            mockMvc.perform(post("/api/v1/tokens")
                            .with(csrf()).with(user(username))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":\"CLI\",\"ttlDays\":366}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("ttlDays"));
        });
    }

    @Test
    @DisplayName("Отзыв возвращает 204 и прекращает действие токена")
    void revoke_stopsBearerAccess() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();
            JsonNode created = createToken(username, "CLI");

            mockMvc.perform(delete("/api/v1/tokens/" + created.get("id").asLong())
                            .with(csrf()).with(user(username)))
                    .andExpect(status().isNoContent());

            mockMvc.perform(get("/api/v1/teams")
                            .header(HttpHeaders.AUTHORIZATION,
                                    "Bearer " + created.get("token").asText()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
        });
    }

    @Test
    @DisplayName("Чужой и несуществующий токен не отзываются и дают 404")
    void revoke_rejectsForeignAndUnknownToken() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String owner = createUser();
            String other = createUser();
            JsonNode created = createToken(owner, "CLI");

            mockMvc.perform(delete("/api/v1/tokens/" + created.get("id").asLong())
                            .with(csrf()).with(user(other)))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
            mockMvc.perform(delete("/api/v1/tokens/999999")
                            .with(csrf()).with(user(owner)))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));

            mockMvc.perform(get("/api/v1/tokens").with(user(owner)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].revokedAt").value(nullValue()));
        });
    }

    @Test
    @DisplayName("Управление токенами требует сессию и CSRF, Bearer не принимается")
    void management_requiresSessionAndCsrf() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String username = createUser();
            JsonNode created = createToken(username, "CLI");

            mockMvc.perform(get("/api/v1/tokens"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
            mockMvc.perform(post("/api/v1/tokens")
                            .with(user(username))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(tokenJson("no-csrf")))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM));
            mockMvc.perform(delete("/api/v1/tokens/" + created.get("id").asLong())
                            .with(user(username)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/tokens")
                            .header(HttpHeaders.AUTHORIZATION,
                                    "Bearer " + created.get("token").asText())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(tokenJson("bearer")))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/v1/tokens").with(user(username)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].name").value("CLI"));
        });
    }

    @Test
    @DisplayName("OpenAPI содержит пути токенов и схемы безопасности")
    void apiDocs_describeTokensAndSchemes() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/tokens']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tokens/{id}']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.sessionAuth.type").value("apiKey")));
    }

    private JsonNode createToken(String username, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/tokens")
                        .with(csrf()).with(user(username))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(tokenJson(name)))
                .andExpect(status().isCreated())
                .andReturn();
        return MAPPER.readTree(result.getResponse().getContentAsString());
    }

    private String createUser() {
        String username = TestUsers.unique("tok_");
        userRepository.insert(username, username + "@example.com", "{bcrypt}hash");
        return username;
    }

    private static String tokenJson(String name) {
        return "{\"name\":\"" + name + "\"}";
    }
}
