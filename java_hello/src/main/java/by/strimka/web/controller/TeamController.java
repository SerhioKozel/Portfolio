package by.strimka.web.controller;

import by.strimka.web.dto.TeamDetailResponse;
import by.strimka.web.dto.TeamRequest;
import by.strimka.web.dto.TeamResponse;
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
 * REST-интерфейс управления командами.
 */
@RestController
@RequestMapping("/api/v1/teams")
@Tag(name = "Команды", description = "Создание, чтение, изменение и удаление команд")
@SecurityRequirements({
        @SecurityRequirement(name = "sessionAuth"),
        @SecurityRequirement(name = "bearerAuth")
})
public class TeamController {

    private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    private final TeamService service;

    /**
     * Создаёт контроллер с сервисом команд.
     */
    public TeamController(TeamService service) {
        this.service = service;
    }

    /**
     * Возвращает все сохранённые команды.
     */
    @GetMapping
    @Operation(summary = "Список команд")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Список команд"),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public List<TeamResponse> list() {
        return service.list();
    }

    /**
     * Создаёт команду и возвращает её с заголовком Location.
     */
    @PostMapping
    @Operation(summary = "Создать команду")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Команда создана"),
            @ApiResponse(responseCode = "400", description = "Ошибка данных",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Нет CSRF-токена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Название занято",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<TeamResponse> create(@RequestBody TeamRequest request) {
        TeamResponse team = service.create(request);
        return ResponseEntity.created(URI.create("/api/v1/teams/" + team.id())).body(team);
    }

    /**
     * Возвращает команду с сохранёнными периодами.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Команда с периодами")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Команда найдена"),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Команда не найдена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public TeamDetailResponse get(@PathVariable("id") long id) {
        return service.get(id);
    }

    /**
     * Изменяет команду.
     */
    @PutMapping("/{id}")
    @Operation(summary = "Изменить команду")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Команда изменена"),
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
            @ApiResponse(responseCode = "409", description = "Название занято",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public TeamResponse update(@PathVariable("id") long id, @RequestBody TeamRequest request) {
        return service.update(id, request);
    }

    /**
     * Удаляет команду и все её периоды.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Удалить команду")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Команда удалена"),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Нет CSRF-токена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Команда не найдена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public void delete(@PathVariable("id") long id) {
        service.delete(id);
    }
}
