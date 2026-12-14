package by.strimka.web.controller;

import by.strimka.web.exception.UsernameTakenException;
import by.strimka.web.service.UserAccountService;
import by.strimka.web.validation.RegistrationValidator;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

/**
 * Страница регистрации: форма и создание учётной записи.
 */
@Controller
public class RegistrationController {

    private final RegistrationValidator validator;
    private final UserAccountService service;

    /**
     * Создаёт контроллер с валидатором и сервисом регистрации.
     */
    public RegistrationController(RegistrationValidator validator, UserAccountService service) {
        this.validator = validator;
        this.service = service;
    }

    /**
     * Показывает пустую форму регистрации.
     */
    @GetMapping("/register")
    public String form(Model model) {
        model.addAttribute("username", "");
        model.addAttribute("email", "");
        return "register";
    }

    /**
     * Проверяет поля и создаёт пользователя. Ошибки возвращают форму с кодом 400.
     */
    @PostMapping("/register")
    public ModelAndView register(
            @RequestParam(name = "username", required = false) String username,
            @RequestParam(name = "email", required = false) String email,
            @RequestParam(name = "password", required = false) String password,
            @RequestParam(name = "confirmation", required = false) String confirmation) {
        Map<String, String> errors = validator.validate(username, email, password, confirmation);
        if (!errors.isEmpty()) {
            return registrationView(username, email, errors);
        }
        try {
            service.register(username, email, password);
        } catch (UsernameTakenException exception) {
            return registrationView(username, email, Map.of("username", exception.getMessage()));
        }
        return new ModelAndView("redirect:/login?registered");
    }

    private static ModelAndView registrationView(String username, String email, Map<String, String> errors) {
        ModelAndView view = new ModelAndView("register");
        view.addObject("username", username == null ? "" : username.trim());
        view.addObject("email", email == null ? "" : email.trim());
        view.addObject("errors", errors);
        view.setStatus(HttpStatus.BAD_REQUEST);
        return view;
    }
}
