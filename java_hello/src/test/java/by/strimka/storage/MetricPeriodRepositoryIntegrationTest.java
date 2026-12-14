package by.strimka.storage;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.domain.Criticality;
import by.strimka.domain.PeriodRecord;
import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.web.WebApplication;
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
class MetricPeriodRepositoryIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private MetricPeriodRepository repository;

    @Test
    @DisplayName("Период сохраняется и читается по команде и месяцу")
    void upsert_findsPeriod() {
        assertTimeout(HANG_GUARD, () -> {
            long teamId = newTeam();
            PeriodRecord record = record(2026, 1, 2.5);

            repository.upsert(teamId, record);

            MetricPeriodRecord stored = repository.findByTeamIdAndPeriod(teamId, 2026, 1).orElseThrow();
            assertEquals(teamId, stored.teamId());
            assertEquals(2026, stored.year());
            assertEquals(1, stored.month());
            assertEquals(2.5, stored.mttr(), 0.0001);
            assertEquals(1, repository.findByTeamId(teamId).size());
        });
    }

    @Test
    @DisplayName("Повторный upsert обновляет метрики того же периода")
    void upsert_updatesExistingPeriod() {
        assertTimeout(HANG_GUARD, () -> {
            long teamId = newTeam();
            repository.upsert(teamId, record(2026, 2, 1.5));
            repository.upsert(teamId, record(2026, 2, 9.5));

            assertEquals(1, repository.findByTeamId(teamId).size());
            assertEquals(9.5, repository.findByTeamIdAndPeriod(teamId, 2026, 2)
                    .orElseThrow()
                    .mttr(), 0.0001);
        });
    }

    @Test
    @DisplayName("Удаление команды каскадно удаляет её периоды")
    void deleteTeam_removesPeriods() {
        assertTimeout(HANG_GUARD, () -> {
            long teamId = newTeam();
            repository.upsert(teamId, record(2026, 3, 3.5));
            assertFalse(repository.findByTeamId(teamId).isEmpty());

            teamRepository.delete(teamId);

            assertTrue(repository.findByTeamId(teamId).isEmpty());
        });
    }

    @Test
    @DisplayName("Удаление периода возвращает признак наличия")
    void deletePeriod_returnsWhetherDeleted() {
        assertTimeout(HANG_GUARD, () -> {
            long teamId = newTeam();
            repository.upsert(teamId, record(2026, 4, 4.5));

            assertTrue(repository.delete(teamId, 2026, 4));
            assertFalse(repository.delete(teamId, 2026, 4));
        });
    }

    private long newTeam() {
        return teamRepository.insert("team_" + UUID.randomUUID(), "Назначение",
                Criticality.BEST_EFFORTS);
    }

    private static PeriodRecord record(int year, int month, double mttr) {
        return new PeriodRecord(year, month, "team", "Назначение", Criticality.BEST_EFFORTS,
                1, 10, 2, 3.5, 4.5, 5.5, 8, 1, mttr);
    }
}
