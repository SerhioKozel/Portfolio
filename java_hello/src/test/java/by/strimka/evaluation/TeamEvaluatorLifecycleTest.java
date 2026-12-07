package by.strimka.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.domain.Criticality;
import by.strimka.domain.PeriodRecord;
import by.strimka.helpers.TestTimeouts;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Жизненный цикл экземпляра: пустой вход и отказ после close().
 */
@Tag("integration")
@Epic("Калькулятор качества")
@Feature("Жизненный цикл TeamEvaluator")
class TeamEvaluatorLifecycleTest {

    @Test
    @DisplayName("Пустой вход даёт пустой результат")
    void evaluateAll_returnsEmpty_forEmptyInput() {
        try (TeamEvaluator evaluator = new TeamEvaluator()) {
            assertEquals(List.of(), evaluator.evaluateAll(List.of()));
        }
    }

    @Test
    @DisplayName("Непустой вход даёт непустой результат с одной записью на команду")
    void evaluateAll_returnsEntryPerTeam() {
        try (TeamEvaluator evaluator = new TeamEvaluator()) {
            List<QualityEntry> entries = evaluator.evaluateAll(List.of(sampleRecord()));
            assertEquals(1, entries.size());
            assertNotNull(entries.get(0));
            assertEquals("Payments", entries.get(0).team().name());
        }
    }

    // Пустой вход после close() не отказывает: задачи не отправляются. Поэтому берём непустую запись.
    @Test
    @DisplayName("После close() расчёт отказывает с RejectedExecutionException")
    void evaluateAll_throws_afterClose() {
        TeamEvaluator evaluator = new TeamEvaluator();
        evaluator.close();
        assertThrows(RejectedExecutionException.class,
                () -> evaluator.evaluateAll(List.of(sampleRecord())));
    }

    // close() во время расчёта: вызывающий поток не должен зависнуть. Допустимы два исхода:
    // полный результат (задачи уже отправлены и доработали) или отказ при отправке (close успел раньше).
    @Test
    @DisplayName("close() во время расчёта не оставляет вызывающий поток без результата")
    void evaluateAll_doesNotHang_whenClosedDuringEvaluation() throws Exception {
        List<PeriodRecord> records = manyTeams(500);
        TeamEvaluator evaluator = new TeamEvaluator();
        ExecutorService caller = Executors.newSingleThreadExecutor();
        try {
            Future<List<QualityEntry>> call = caller.submit(() -> evaluator.evaluateAll(records));
            evaluator.close();
            try {
                List<QualityEntry> entries = call.get(TestTimeouts.HANG_GUARD.toSeconds(), TimeUnit.SECONDS);
                assertEquals(500, entries.size());
            } catch (ExecutionException exception) {
                assertTrue(exception.getCause() instanceof RejectedExecutionException,
                        "ожидался отказ при отправке, получено: " + exception.getCause());
            }
        } finally {
            caller.shutdownNow();
        }
    }

    // Команды с уникальными именами: каждая даёт отдельную задачу в пуле.
    private static List<PeriodRecord> manyTeams(int count) {
        List<PeriodRecord> records = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            records.add(new PeriodRecord(2026, 9, "Team" + i, "Платежи", Criticality.BEST_EFFORTS,
                    5, 100, 30, 200, 1000, 50, 40, 1, 30));
        }
        return records;
    }

    // Запись из samples/valid/all-metrics-passed.csv, только одна строка.
    private static PeriodRecord sampleRecord() {
        return new PeriodRecord(2026, 9, "Payments", "Платежи", Criticality.BEST_EFFORTS,
                5, 100, 30, 200, 1000, 50, 40, 1, 30);
    }
}
