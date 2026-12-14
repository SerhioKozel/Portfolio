package by.strimka.web.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

/**
 * Для API отдаёт {@code 401 ProblemDetail}, для страниц перенаправляет на вход.
 * Выбор идёт по пути запроса, а не по заголовку {@code Accept}, поэтому поведение
 * одинаково для браузера, curl и MockMvc.
 */
public class PathAwareAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final AuthenticationEntryPoint pages = new LoginUrlAuthenticationEntryPoint("/login");

    /**
     * Создаёт обработчик с делегатом для API.
     */
    public PathAwareAuthenticationEntryPoint(
            RestAuthenticationEntryPoint restAuthenticationEntryPoint) {
        this.restAuthenticationEntryPoint = restAuthenticationEntryPoint;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException exception) throws IOException, ServletException {
        if (request.getRequestURI().startsWith("/api/")) {
            restAuthenticationEntryPoint.commence(request, response, exception);
        } else {
            pages.commence(request, response, exception);
        }
    }
}
