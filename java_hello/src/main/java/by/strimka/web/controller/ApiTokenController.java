package by.strimka.web.controller;

import by.strimka.storage.UserAccount;
import by.strimka.storage.UserRepository;
import by.strimka.web.dto.ApiTokenCreateRequest;
import by.strimka.web.dto.ApiTokenCreatedResponse;
import by.strimka.web.dto.ApiTokenResponse;
import by.strimka.web.service.ApiTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Управление API-токенами. Доступно только из браузерной сессии: Bearer-токен
 * не может выпустить новый токен.
 */
@RestController
@RequestMapping("/api/v1/tokens")
@Tag(name = "API-токены", description = "Выпуск, список и отзыв токенов внешнего доступа")
@SecurityRequirement(name = "sessionAuth")
public class ApiTokenController {

    private static final String PROBLEM = MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    private final ApiTokenService service;
    private final UserRepository users;

    /**
     * Создаёт контроллер с сервисом токенов и репозиторием пользователей.
     */
    public ApiTokenController(ApiTokenService service, UserRepository users) {
        this.service = service;
        this.users = users;
    }

    /**
     * Возвращает метаданные токенов текущего пользователя.
     */
    @GetMapping
    @Operation(summary = "Список токенов", description = "Сам токен и его хеш не возвращаются.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Список токенов"),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public List<ApiTokenResponse> list(Authentication authentication) {
        return service.list(currentUser(authentication).id());
    }

    /**
     * Выпускает токен и возвращает его исходное значение один раз.
     */
    @PostMapping
    @Operation(summary = "Выпустить токен",
            description = "Исходное значение токена показывается только в этом ответе.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Токен выпущен"),
            @ApiResponse(responseCode = "400", description = "Ошибка данных",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Нет CSRF-токена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "409", description = "Имя токена занято",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public ResponseEntity<ApiTokenCreatedResponse> create(
            @RequestBody ApiTokenCreateRequest request, Authentication authentication) {
        ApiTokenCreatedResponse created = service.create(currentUser(authentication).id(), request);
        return ResponseEntity.created(URI.create("/api/v1/tokens/" + created.id()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(created);
    }

    /**
     * Отзывает токен текущего пользователя.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Отозвать токен", description = "Отзыв действует немедленно.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Токен отозван"),
            @ApiResponse(responseCode = "401", description = "Нет входа",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "403", description = "Нет CSRF-токена",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class))),
            @ApiResponse(responseCode = "404", description = "Токен не найден",
                    content = @Content(mediaType = PROBLEM,
                            schema = @Schema(implementation = ProblemDetail.class)))
    })
    public void delete(@PathVariable("id") long id, Authentication authentication) {
        service.revoke(currentUser(authentication).id(), id);
    }

    private UserAccount currentUser(Authentication authentication) {
        return users.findByUsername(authentication.getName())
                .orElseThrow(() -> new IllegalStateException(
                        "сессия ссылается на отсутствующего пользователя"));
    }
}
