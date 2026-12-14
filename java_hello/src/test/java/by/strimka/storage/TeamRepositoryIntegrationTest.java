package by.strimka.storage;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.domain.Criticality;
import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.web.WebApplication;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

@Tag("integration")
@SpringBootTest(classes = WebApplication.class)
@Transactional
class TeamRepositoryIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private TeamRepository repository;

    @Test
    @DisplayName("Команда сохраняется, читается по идентификатору и названию")
    void insert_findsTeam() {
        assertTimeout(HANG_GUARD, () -> {
            String name = uniqueName();
            long id = repository.insert(name, "Назначение", Criticality.BUSINESS_CRITICAL);

            TeamRecord byId = repository.findById(id).orElseThrow();
            TeamRecord byName = repository.findByName(name).orElseThrow();

            assertEquals(id, byName.id());
            assertEquals(name, byId.name());
            assertEquals("Назначение", byId.purpose());
            assertEquals(Criticality.BUSINESS_CRITICAL, byId.criticality());
        });
    }

    @Test
    @DisplayName("Повторный upsert обновляет команду, не создавая дубликат")
    void upsert_updatesExistingTeam() {
        assertTimeout(HANG_GUARD, () -> {
            String name = uniqueName();
            long firstId = repository.upsert(name, "Старое назначение", Criticality.BEST_EFFORTS);
            long secondId = repository.upsert(name, "Новое назначение", Criticality.MISSION_CRITICAL);

            assertEquals(firstId, secondId);
            TeamRecord stored = repository.findById(firstId).orElseThrow();
            assertEquals("Новое назначение", stored.purpose());
            assertEquals(Criticality.MISSION_CRITICAL, stored.criticality());
        });
    }

    @Test
    @DisplayName("Обновление и удаление команды возвращают признак наличия")
    void updateAndDelete_changeTeam() {
        assertTimeout(HANG_GUARD, () -> {
            long id = repository.insert(uniqueName(), "Назначение", Criticality.BEST_EFFORTS);

            assertTrue(repository.update(id, uniqueName(), "Другое назначение",
                    Criticality.BUSINESS_CRITICAL));
            assertTrue(repository.delete(id));
            assertFalse(repository.findById(id).isPresent());
            assertFalse(repository.delete(id));
        });
    }

    @Test
    @DisplayName("Название команды уникально")
    void insert_rejectsDuplicateName() {
        assertTimeout(HANG_GUARD, () -> {
            String name = uniqueName();
            repository.insert(name, "Назначение", Criticality.BEST_EFFORTS);

            assertThrows(DataIntegrityViolationException.class,
                    () -> repository.insert(name, "Другое назначение", Criticality.BEST_EFFORTS));
        });
    }

    private static String uniqueName() {
        return "team_" + UUID.randomUUID();
    }
}
