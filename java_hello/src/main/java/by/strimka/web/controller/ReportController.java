package by.strimka.web.controller;

import by.strimka.web.dto.ReportResponse;
import by.strimka.web.exception.InvalidCsvDataException;
import by.strimka.web.service.Calculation;
import by.strimka.web.service.ReportImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * REST-эндпоинт расчёта отчёта по CSV.
 */
@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Отчёты", description = "Расчёт метрик качества и DORA по CSV")
public class ReportController {

    private final ReportImportService service;

    /**
     * Создаёт контроллер с сервисом импорта.
     */
    public ReportController(ReportImportService service) {
        this.service = service;
    }

    /**
     * Принимает CSV, возвращает отчёт и сохраняет принятые записи.
     * Частичный отчёт тоже приходит с кодом 200.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Рассчитать отчёт по CSV",
            description = "Принимает CSV в части file и возвращает отчёт по метрикам качества и DORA.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Отчёт рассчитан",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ReportResponse.class))),
            @ApiResponse(responseCode = "400", description = "Ошибка входных данных",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "413", description = "Файл больше 10 МБ",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "500", description = "Внутренняя ошибка",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ReportResponse create(@RequestPart("file") MultipartFile file) {
        try (InputStream stream = file.getInputStream()) {
            Calculation calculation = service.importReport(stream);
            return ReportResponse.from(calculation);
        } catch (IOException exception) {
            throw InvalidCsvDataException.fileLevel("файл не читается");
        }
    }
}
