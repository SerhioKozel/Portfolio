package by.strimka.web.controller;

import by.strimka.storage.UserAccount;
import by.strimka.storage.UserRepository;
import by.strimka.web.dto.ApiTokenCreateRequest;
import by.strimka.web.dto.ApiTokenCreatedResponse;
import by.strimka.web.dto.ApiTokenResponse;
import by.strimka.web.dto.FieldErrorDto;
import by.strimka.web.exception.ConflictException;
import by.strimka.web.exception.InvalidApiDataException;
import by.strimka.web.exception.ResourceNotFoundException;
import by.strimka.web.service.ApiTokenService;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Страница управления API-токенами. Исходное значение токена показывается один раз
 * через flash-атрибут и исчезает после перезагрузки страницы.
 */
@Controller
@RequestMapping("/app/tokens")
public class TokenPageController {

    private final ApiTokenService service;
    private final UserRepository users;

    /**
     * Создаёт контроллер с сервисом токенов и репозиторием пользователей.
     */
    public TokenPageController(ApiTokenService service, UserRepository users) {
        this.service = service;
        this.users = users;
    }

    /**
     * Показывает выпущенные токены и форму выпуска.
     */
    @GetMapping
    public String page(Authentication authentication, Model model) {
        List<ApiTokenResponse> tokens = service.list(currentUser(authentication).id());
        model.addAttribute("username", authentication.getName());
        model.addAttribute("tokens", tokens);
        return "tokens";
    }

    /**
     * Выпускает токен, показывает его один раз и возвращается к списку.
     */
    @PostMapping
    public String create(@RequestParam("name") String name,
            @RequestParam(value = "ttlDays", required = false) Integer ttlDays,
            Authentication authentication, RedirectAttributes redirect) {
        try {
            ApiTokenCreatedResponse created = service.create(currentUser(authentication).id(),
                    new ApiTokenCreateRequest(name, ttlDays));
            redirect.addFlashAttribute("createdToken", created);
            redirect.addFlashAttribute("notice", "Токен выпущен");
        } catch (InvalidApiDataException exception) {
            redirect.addFlashAttribute("error", messages(exception));
        } catch (ConflictException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
        }
        return "redirect:/app/tokens";
    }

    /**
     * Отзывает токен текущего пользователя.
     */
    @PostMapping("/{id}/delete")
    public String revoke(@PathVariable("id") long id, Authentication authentication,
            RedirectAttributes redirect) {
        try {
            service.revoke(currentUser(authentication).id(), id);
            redirect.addFlashAttribute("notice", "Токен отозван");
        } catch (ResourceNotFoundException exception) {
            redirect.addFlashAttribute("error", exception.getMessage());
        }
        return "redirect:/app/tokens";
    }

    private UserAccount currentUser(Authentication authentication) {
        return users.findByUsername(authentication.getName())
                .orElseThrow(() -> new IllegalStateException(
                        "сессия ссылается на отсутствующего пользователя"));
    }

    private static String messages(InvalidApiDataException exception) {
        return String.join("; ", exception.errors().stream().map(FieldErrorDto::message).toList());
    }
}
