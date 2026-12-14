package by.strimka.web;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import by.strimka.domain.Criticality;
import by.strimka.domain.PeriodRecord;
import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.helpers.TestUsers;
import by.strimka.storage.MetricPeriodRepository;
import by.strimka.storage.TeamRepository;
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
class DashboardIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private MetricPeriodRepository periodRepository;

    @Test
    @DisplayName("Дашборд показывает сохранённую команду и не рисует таблицу метрик")
    void dashboard_showsSavedTeamWithoutMetricTable() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String name = createTeamWithPeriod();

            mockMvc.perform(get("/app").with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(view().name("app"))
                    .andExpect(content().string(containsString(name)))
                    .andExpect(content().string(containsString("Средний балл")))
                    .andExpect(content().string(containsString("data-chart=\"monthly-trend\"")))
                    .andExpect(content().string(containsString("id=\"dashboard-data\"")))
                    .andExpect(content().string(containsString("metrics-theme")))
                    .andExpect(content().string(containsString("<noscript>")))
                    .andExpect(content().string(containsString("class=\"visually-hidden\"")))
                    .andExpect(content().string(containsString("<caption>Средний балл по месяцам</caption>")))
                    .andExpect(content().string(containsString("data-upload-form")))
                    .andExpect(content().string(containsString("id=\"upload-error\"")))
                    .andExpect(content().string(not(containsString("<table class=\"month\""))));
        });
    }

    @Test
    @DisplayName("Страница команды показывает графики и точные значения метрик")
    void teamPage_showsChartsAndMetricTable() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String name = createTeamWithPeriod();
            long id = teamRepository.findByName(name).orElseThrow().id();

            mockMvc.perform(get("/app/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(view().name("team"))
                    .andExpect(content().string(containsString(name)))
                    .andExpect(content().string(containsString("Точные значения метрик")))
                    .andExpect(content().string(containsString("PROD_BUGS_SHARE")))
                    .andExpect(content().string(containsString("data-chart=\"team-trend\"")))
                    .andExpect(content().string(containsString("id=\"team-data\"")))
                    .andExpect(content().string(containsString("<noscript>")))
                    .andExpect(content().string(containsString("Уровни метрик за последний месяц")))
                    .andExpect(content().string(containsString("<table class=\"month\"")));
        });
    }

    @Test
    @DisplayName("Команда без периодов открывается с пустым состоянием")
    void teamPage_withoutPeriodsShowsEmptyState() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            String name = TestUsers.unique("dash_empty_");
            long id = teamRepository.upsert(name, "Проверка", Criticality.BEST_EFFORTS);

            mockMvc.perform(get("/app/teams/{id}", id).with(user("tester")))
                    .andExpect(status().isOk())
                    .andExpect(view().name("team"))
                    .andExpect(content().string(containsString(name)))
                    .andExpect(content().string(containsString("нет сохранённых периодов")));
        });
    }

    @Test
    @DisplayName("Неизвестная команда даёт страницу 404")
    void teamPage_unknownIdReturnsNotFound() {
        assertTimeoutPreemptively(HANG_GUARD, () -> mockMvc
                .perform(get("/app/teams/{id}", 999_999_999L).with(user("tester")))
                .andExpect(status().isNotFound())
                .andExpect(view().name("error"))
                .andExpect(content().string(containsString("Команда не найдена"))));
    }

    @Test
    @DisplayName("Гость перенаправляется со страницы команды на вход")
    void teamPage_guestRedirectsToLogin() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            long id = teamRepository.upsert(TestUsers.unique("dash_guest_"), "Проверка",
                    Criticality.BEST_EFFORTS);

            mockMvc.perform(get("/app/teams/{id}", id))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(result -> assertTrue(
                            result.getResponse().getRedirectedUrl().contains("/login")));
        });
    }

    private String createTeamWithPeriod() {
        String name = TestUsers.unique("dash_");
        long teamId = teamRepository.upsert(name, "Проверка", Criticality.BEST_EFFORTS);
        periodRepository.upsert(teamId, new PeriodRecord(2026, 9, name, "Проверка",
                Criticality.BEST_EFFORTS, 5, 100, 30, 200, 1000, 50, 40, 1, 30));
        return name;
    }
}
