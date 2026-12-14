package by.strimka.web.service;

import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.storage.MetricPeriodRecord;
import by.strimka.storage.MetricPeriodRepository;
import by.strimka.storage.TeamRecord;
import by.strimka.storage.TeamRepository;
import by.strimka.web.WebApplication;
import by.strimka.web.exception.InvalidCsvDataException;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@Tag("integration")
@SpringBootTest(classes = WebApplication.class)
@Transactional
class ReportImportServiceIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private ReportImportService importService;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private MetricPeriodRepository periodRepository;

    @Test
    @DisplayName("Импорт сохраняет команду и её период")
    void import_savesTeamAndPeriod() {
        assertTimeout(HANG_GUARD, () -> {
            String team = uniqueTeam();
            Calculation result = importCsv(csv(row(team, 1, 2.5)));

            assertEquals(1, result.records().size());
            TeamRecord saved = teamRepository.findByName(team).orElseThrow();
            MetricPeriodRecord period = periodRepository
                    .findByTeamIdAndPeriod(saved.id(), 2026, 1)
                    .orElseThrow();
            assertEquals(2.5, period.mttr(), 0.0001);
            assertEquals(1, periodRepository.findByTeamId(saved.id()).size());
        });
    }

    @Test
    @DisplayName("Команда с ошибкой не сохраняется, остальные команды сохраняются")
    void import_skipsTeamWithError() {
        assertTimeout(HANG_GUARD, () -> {
            String good = uniqueTeam();
            String broken = uniqueTeam();
            Calculation result = importCsv(csv(brokenRow(broken), row(good, 2, 1.5)));

            assertTrue(result.excludedTeams().contains(broken));
            assertFalse(teamRepository.findByName(broken).isPresent());
            assertTrue(teamRepository.findByName(good).isPresent());
        });
    }

    @Test
    @DisplayName("Отклонённый файл не пишет команды в базу")
    void import_rejectedFileWritesNothing() {
        assertTimeout(HANG_GUARD, () -> {
            String broken = uniqueTeam();
            assertThrows(InvalidCsvDataException.class, () -> importCsv(csv(brokenRow(broken))));
            assertTrue(teamRepository.findByName(broken).isEmpty());
        });
    }

    @Test
    @DisplayName("Повторный импорт обновляет период без дубликата")
    void import_updatesExistingPeriod() {
        assertTimeout(HANG_GUARD, () -> {
            String team = uniqueTeam();
            importCsv(csv(row(team, 3, 1.5)));
            importCsv(csv(row(team, 3, 9.5)));

            TeamRecord saved = teamRepository.findByName(team).orElseThrow();
            assertEquals(1, periodRepository.findByTeamId(saved.id()).size());
            MetricPeriodRecord period = periodRepository
                    .findByTeamIdAndPeriod(saved.id(), 2026, 3)
                    .orElseThrow();
            assertEquals(9.5, period.mttr(), 0.0001);
        });
    }

    @Test
    @DisplayName("Импорт сохраняет несколько периодов одной команды")
    void import_savesSeveralPeriods() {
        assertTimeout(HANG_GUARD, () -> {
            String team = uniqueTeam();
            importCsv(csv(row(team, 4, 1.0), row(team, 5, 2.0)));

            TeamRecord saved = teamRepository.findByName(team).orElseThrow();
            assertEquals(2, periodRepository.findByTeamId(saved.id()).size());
        });
    }

    private Calculation importCsv(String text) {
        return importService.importReport(
                new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static String row(String team, int month, double mttr) {
        return month + ";2026;" + team + ";Назначение;BestEfforts;5;100;30;200;1000;50;40;1;" + mttr;
    }

    private static String brokenRow(String team) {
        return "2;2026;" + team + ";Назначение;BestEfforts;5;100;30;200,5;1000;50;40;1;30";
    }

    private static String uniqueTeam() {
        return "imp_" + UUID.randomUUID();
    }
}
