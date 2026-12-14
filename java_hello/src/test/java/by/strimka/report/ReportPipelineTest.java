package by.strimka.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.domain.PeriodRecord;
import by.strimka.evaluation.TeamEvaluator;
import by.strimka.helpers.CsvFixtures;
import by.strimka.input.CsvReadError;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Компонентные тесты общего конвейера: разбор, валидация, расчёт и отчёт.
 */
@Tag("integration")
class ReportPipelineTest {

    private static final String HEADER = CsvFixtures.HEADER;
    private static final String ROW = CsvFixtures.VALID_ROW;

    @Test
    @DisplayName("Корректный CSV даёт рассчитанный отчёт")
    void process_returnsCalculatedReport() {
        ReportPipeline.Result result = process(HEADER + "\n" + ROW + "\n");
        assertTrue(result instanceof ReportPipeline.Result.Calculated);
        ReportPipeline.Result.Calculated calculated = (ReportPipeline.Result.Calculated) result;
        assertTrue(calculated.errors().isEmpty());
        assertEquals("Payments", calculated.report().entries().get(0).team().name());
    }

    @Test
    @DisplayName("Рассчитанный результат содержит принятые записи для сохранения")
    void process_carriesAcceptedRecords() {
        String broken = "9;2026;Broken;Тест;BestEfforts;5;100;30;200,5;1000;50;40;1;30";
        ReportPipeline.Result result = process(HEADER + "\n" + broken + "\n" + ROW + "\n");
        ReportPipeline.Result.Calculated calculated = (ReportPipeline.Result.Calculated) result;
        assertEquals(1, calculated.records().size());
        PeriodRecord record = calculated.records().get(0);
        assertEquals("Payments", record.teamName());
        assertEquals(2026, record.year());
        assertEquals(9, record.month());
    }

    @Test
    @DisplayName("Файл только с заголовком отклоняется")
    void process_rejectsHeaderOnlyFile() {
        ReportPipeline.Result result = process(HEADER + "\n");
        assertTrue(result instanceof ReportPipeline.Result.Rejected);
        ReportPipeline.Result.Rejected rejected = (ReportPipeline.Result.Rejected) result;
        assertEquals(new CsvReadError(0, null, "нет строк данных после заголовка"), rejected.errors().get(0));
    }

    @Test
    @DisplayName("Некорректная UTF-8 классифицируется как ошибка кодировки")
    void process_rejectsNonUtf8() {
        ReportPipeline.Result result = processBytes(new byte[] {(byte) 0xFF, 0x41});
        assertTrue(result instanceof ReportPipeline.Result.Rejected);
        ReportPipeline.Result.Rejected rejected = (ReportPipeline.Result.Rejected) result;
        assertEquals("файл не в кодировке UTF-8", rejected.errors().get(0).message());
    }

    private static ReportPipeline.Result process(String text) {
        return processBytes(text.getBytes(StandardCharsets.UTF_8));
    }

    private static ReportPipeline.Result processBytes(byte[] bytes) {
        try (TeamEvaluator evaluator = new TeamEvaluator()) {
            return ReportPipeline.process(new ByteArrayInputStream(bytes), evaluator::evaluateAll);
        }
    }
}
