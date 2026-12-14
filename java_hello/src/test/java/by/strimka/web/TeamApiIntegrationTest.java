package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.helpers.TestUsers;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(SecurityMvcConfig.class)
class TeamApiIntegrationTest extends PostgresIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Создание команды возвращает 201, Location и сохранённые поля")
    void create_returnsCreatedTeam() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String name = uniqueTeam();
            MvcResult result = mockMvc.perform(post("/api/v1/teams")
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(teamJson(name, "Платежи", "BestEfforts")))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.name").value(name))
                    .andExpect(jsonPath("$.criticality").value("BestEfforts"))
                    .andReturn();
            long id = id(result);
            mockMvc.perform(get("/api/v1/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(name))
                    .andExpect(jsonPath("$.periods").isEmpty());
        });
    }

    @Test
    @DisplayName("Список команд содержит созданную команду")
    void list_containsCreatedTeam() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String name = uniqueTeam();
            createTeam(name);
            MvcResult result = mockMvc.perform(get("/api/v1/teams").with(user("tester")))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode teams = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertTrue(teams.findValuesAsText("name").contains(name));
        });
    }

    @Test
    @DisplayName("Повторное имя команды даёт 409")
    void create_duplicateName_returnsConflict() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String name = uniqueTeam();
            createTeam(name);
            mockMvc.perform(post("/api/v1/teams")
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(teamJson(name, "Другое", "BusinessCritical")))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                    .andExpect(jsonPath("$.title").value("Конфликт"));
        });
    }

    @Test
    @DisplayName("Пустое имя команды даёт 400 со списком полей")
    void create_blankName_returnsBadRequest() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc.perform(post("/api/v1/teams")
                        .with(csrf()).with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(teamJson("  ", "Платежи", "BestEfforts")))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.errors[0].field").value("name")));
    }

    @Test
    @DisplayName("Неизвестная команда даёт 404")
    void get_unknownTeam_returnsNotFound() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/api/v1/teams/{id}", Long.MAX_VALUE).with(user("tester")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.title").value("Не найдено")));
    }

    @Test
    @DisplayName("Изменение команды сохраняет новые поля")
    void update_changesTeam() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            String newName = uniqueTeam();
            mockMvc.perform(put("/api/v1/teams/{id}", id)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(teamJson(newName, "Новое назначение", "MissionCritical")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(newName))
                    .andExpect(jsonPath("$.purpose").value("Новое назначение"))
                    .andExpect(jsonPath("$.criticality").value("MissionCritical"));
            mockMvc.perform(get("/api/v1/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(newName));
        });
    }

    @Test
    @DisplayName("Переименование в занятое имя даёт 409 и не меняет команду")
    void update_toTakenName_returnsConflict() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String occupied = uniqueTeam();
            createTeam(occupied);
            String own = uniqueTeam();
            long id = createTeam(own);
            mockMvc.perform(put("/api/v1/teams/{id}", id)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(teamJson(occupied, "Назначение", "BestEfforts")))
                    .andExpect(status().isConflict());
            mockMvc.perform(get("/api/v1/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(own));
        });
    }

    @Test
    @DisplayName("Удаление команды возвращает 204 и убирает её из API")
    void delete_removesTeam() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            mockMvc.perform(delete("/api/v1/teams/{id}", id)
                            .with(csrf()).with(user("tester")))
                    .andExpect(status().isNoContent());
            mockMvc.perform(get("/api/v1/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isNotFound());
        });
    }

    @Test
    @DisplayName("Повторное удаление команды даёт 404")
    void delete_unknownTeam_returnsNotFound() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(delete("/api/v1/teams/{id}", Long.MAX_VALUE)
                        .with(csrf()).with(user("tester")))
                .andExpect(status().isNotFound()));
    }

    @Test
    @DisplayName("Создание периода возвращает 201 и период в команде")
    void createPeriod_returnsCreatedPeriod() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            mockMvc.perform(post("/api/v1/teams/{id}/periods", id)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(periodJson(9, 2.5)))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.month").value(9))
                    .andExpect(jsonPath("$.mttr").value(2.5));
            mockMvc.perform(get("/api/v1/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.periods.length()").value(1))
                    .andExpect(jsonPath("$.periods[0].mttr").value(2.5));
        });
    }

    @Test
    @DisplayName("Дубликат периода даёт 409")
    void createPeriod_duplicate_returnsConflict() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            createPeriod(id, 9, 2.5);
            mockMvc.perform(post("/api/v1/teams/{id}/periods", id)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(periodJson(9, 3.5)))
                    .andExpect(status().isConflict());
        });
    }

    @Test
    @DisplayName("Замена периода идемпотентна и не создаёт дубликат")
    void updatePeriod_replacesIdempotently() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            createPeriod(id, 9, 2.5);
            mockMvc.perform(put("/api/v1/teams/{id}/periods/{year}/{month}", id, 2026, 9)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(periodUpdateJson(9.5)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.mttr").value(9.5));
            mockMvc.perform(put("/api/v1/teams/{id}/periods/{year}/{month}", id, 2026, 9)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(periodUpdateJson(9.5)))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/v1/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.periods.length()").value(1))
                    .andExpect(jsonPath("$.periods[0].mttr").value(9.5));
        });
    }

    @Test
    @DisplayName("Замена отсутствующего периода даёт 404")
    void updatePeriod_unknown_returnsNotFound() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            mockMvc.perform(put("/api/v1/teams/{id}/periods/{year}/{month}", id, 2026, 8)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(periodUpdateJson(1.5)))
                    .andExpect(status().isNotFound());
        });
    }

    @Test
    @DisplayName("Удаление периода возвращает 204, повторное — 404")
    void deletePeriod_removesPeriod() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            createPeriod(id, 9, 2.5);
            mockMvc.perform(delete("/api/v1/teams/{id}/periods/{year}/{month}", id, 2026, 9)
                            .with(csrf()).with(user("tester")))
                    .andExpect(status().isNoContent());
            mockMvc.perform(get("/api/v1/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.periods").isEmpty());
            mockMvc.perform(delete("/api/v1/teams/{id}/periods/{year}/{month}", id, 2026, 9)
                            .with(csrf()).with(user("tester")))
                    .andExpect(status().isNotFound());
        });
    }

    @Test
    @DisplayName("Неверные метрики периода дают 400")
    void createPeriod_invalidMetrics_returnsBadRequest() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = createTeam(uniqueTeam());
            mockMvc.perform(post("/api/v1/teams/{id}/periods", id)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(periodJson(13, 2.5)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("month"));
            mockMvc.perform(post("/api/v1/teams/{id}/periods", id)
                            .with(csrf()).with(user("tester"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"year\":2026,\"month\":9,\"prodBugs\":1,\"closedTasks\":1,"
                                    + "\"testBugs\":1,\"testingTime\":1,\"leadTime\":1,"
                                    + "\"changesLeadTime\":1,\"releases\":1,\"failures\":2,\"mttr\":1}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("failures"));
        });
    }

    @Test
    @DisplayName("Гость получает 401 в формате problem+json")
    void list_unauthenticated_returnsUnauthorized() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc.perform(get("/api/v1/teams"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM)));
    }

    @Test
    @DisplayName("Запись без CSRF-токена получает 403")
    void create_withoutCsrf_returnsForbidden() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc.perform(post("/api/v1/teams")
                        .with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(teamJson(uniqueTeam(), "Платежи", "BestEfforts")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(PROBLEM)));
    }

    @Test
    @DisplayName("Периоды неизвестной команды дают 404")
    void listPeriods_unknownTeam_returnsNotFound() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/api/v1/teams/{id}/periods", Long.MAX_VALUE).with(user("tester")))
                .andExpect(status().isNotFound()));
    }

    @Test
    @DisplayName("OpenAPI описывает команды, периоды и схемы безопасности")
    void apiDocs_describesTeamApi() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            MvcResult result = mockMvc.perform(get("/v3/api-docs"))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode document = MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
            assertNotNull(document.at("/paths/~1api~1v1~1teams").get("get"));
            assertNotNull(document.at("/paths/~1api~1v1~1teams~1{id}").get("get"));
            assertNotNull(document.at("/paths/~1api~1v1~1teams~1{id}~1periods").get("post"));
            assertNotNull(document.at(
                    "/paths/~1api~1v1~1teams~1{id}~1periods~1{year}~1{month}").get("put"));
            assertFalse(document.at("/components/securitySchemes/sessionAuth").isMissingNode());
            assertFalse(document.at("/components/securitySchemes/bearerAuth").isMissingNode());
        });
    }

    private long createTeam(String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/teams")
                        .with(csrf()).with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(teamJson(name, "Платежи", "BestEfforts")))
                .andExpect(status().isCreated())
                .andReturn();
        return id(result);
    }

    private void createPeriod(long teamId, int month, double mttr) throws Exception {
        mockMvc.perform(post("/api/v1/teams/{id}/periods", teamId)
                        .with(csrf()).with(user("tester"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(periodJson(month, mttr)))
                .andExpect(status().isCreated());
    }

    private static long id(MvcResult result) throws Exception {
        return MAPPER.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .get("id").asLong();
    }

    private static String uniqueTeam() {
        return TestUsers.unique("api");
    }

    private static String teamJson(String name, String purpose, String criticality) {
        return "{\"name\":\"" + name + "\",\"purpose\":\"" + purpose
                + "\",\"criticality\":\"" + criticality + "\"}";
    }

    private static String periodJson(int month, double mttr) {
        return "{\"year\":2026,\"month\":" + month + ",\"prodBugs\":5,\"closedTasks\":100,"
                + "\"testBugs\":30,\"testingTime\":200,\"leadTime\":1000,\"changesLeadTime\":50,"
                + "\"releases\":40,\"failures\":1,\"mttr\":" + mttr + "}";
    }

    private static String periodUpdateJson(double mttr) {
        return "{\"prodBugs\":5,\"closedTasks\":100,\"testBugs\":30,\"testingTime\":200,"
                + "\"leadTime\":1000,\"changesLeadTime\":50,\"releases\":40,\"failures\":1,"
                + "\"mttr\":" + mttr + "}";
    }
}
