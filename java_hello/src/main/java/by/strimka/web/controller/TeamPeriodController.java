package by.strimka.web.controller;

import by.strimka.web.dto.PeriodRequest;
import by.strimka.web.dto.PeriodResponse;
import by.strimka.web.dto.PeriodUpdateRequest;
import by.strimka.web.service.TeamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST-интерфейс метрик команды по месяцам.
 */
@RestController
@RequestMapping("/api/v1/teams/{id}/periods")
@Tag(name = "Периоды", description = "Метрики команды по месяцам")
@SecurityRequirements({
        @SecurityRequirement(name = "sessionAuth"),
        @SecurityRequirement(name = "bearerAuth")
})
public class TeamPeriodController {

    private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    private final TeamService service;

    /**
     * Создаёт контроллер с сервисом команд и периодов.
     */
    public TeamPeriodController(TeamService service) {
        this.service = service;
    }

    /**
     * Возвращает периоды команды в порядке месяцев.
     */
    @GetMapping
    @Operation(summary = "Список периодов команды")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Периоды команды"),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Команда не найдена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public List<PeriodResponse> list(@PathVariable("id") long id) {
        return service.listPeriods(id);
    }

    /**
     * Создаёт период команды и возвращает его с заголовком Location.
     */
    @PostMapping
    @Operation(summary = "Создать период")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Период создан"),
            @ApiResponse(responseCode = "400", description = "Ошибка данных",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Нет CSRF-токена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Команда не найдена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Период уже существует",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<PeriodResponse> create(@PathVariable("id") long id,
                                                 @RequestBody PeriodRequest request) {
        PeriodResponse period = service.createPeriod(id, request);
        URI location = URI.create("/api/v1/teams/" + id + "/periods/"
                + period.year() + "/" + period.month());
        return ResponseEntity.created(location).body(period);
    }

    /**
     * Заменяет метрики существующего периода.
     */
    @PutMapping("/{year}/{month}")
    @Operation(summary = "Заменить период")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Период заменён"),
            @ApiResponse(responseCode = "400", description = "Ошибка данных",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Нет CSRF-токена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Команда или период не найдены",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public PeriodResponse update(@PathVariable("id") long id, @PathVariable("year") int year,
                                 @PathVariable("month") int month,
                                 @RequestBody PeriodUpdateRequest request) {
        return service.updatePeriod(id, year, month, request);
    }

    /**
     * Удаляет период команды.
     */
    @DeleteMapping("/{year}/{month}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить период")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Период удалён"),
            @ApiResponse(responseCode = "400", description = "Ошибка года или месяца",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Нет CSRF-токена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Команда или период не найдены",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public void delete(@PathVariable("id") long id, @PathVariable("year") int year,
                       @PathVariable("month") int month) {
        service.deletePeriod(id, year, month);
    }
}
