package by.strimka.web.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;

/**
 * Для API отдаёт {@code 403 ProblemDetail}, для страниц — стандартную страницу ошибки.
 * Нужен CSRF-фильтру: без токена он отклоняет запрос раньше фильтра авторизации.
 */
public class PathAwareAccessDeniedHandler implements AccessDeniedHandler {

    private final RestAccessDeniedHandler restAccessDeniedHandler;
    private final AccessDeniedHandler pages = new AccessDeniedHandlerImpl();

    /**
     * Создаёт обработчик с делегатом для API.
     */
    public PathAwareAccessDeniedHandler(RestAccessDeniedHandler restAccessDeniedHandler) {
        this.restAccessDeniedHandler = restAccessDeniedHandler;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
            AccessDeniedException exception) throws IOException, ServletException {
        if (request.getRequestURI().startsWith("/api/")) {
            restAccessDeniedHandler.handle(request, response, exception);
        } else {
            pages.handle(request, response, exception);
        }
    }
}
