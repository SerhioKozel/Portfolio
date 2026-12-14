package by.strimka.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Показывает страницу входа. Обработку POST /login выполняет Spring Security.
 */
@Controller
public class LoginController {

    /**
     * Отдаёт форму входа.
     */
    @GetMapping("/login")
    public String login() {
        return "login";
    }
}
