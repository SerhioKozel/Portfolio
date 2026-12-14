package by.strimka.web.exception;

import by.strimka.web.service.DashboardService;
import by.strimka.web.view.DashboardView;
import by.strimka.web.view.InlineJson;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

/**
 * Обрабатывает превышение размера загрузки для API и страниц.
 * Совет глобальный, потому что ошибка возникает при разборе multipart
 * ещё до выбора обработчика, и совет с выбором по контроллеру не применяется.
 */
@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class UploadSizeExceptionHandler {

    private static final String MESSAGE = "размер файла превышает 10 МБ";

    private final DashboardService dashboardService;

    /**
     * Создаёт совет с сервисом дашборда, чтобы страница ошибки оставалась полной.
     */
    public UploadSizeExceptionHandler(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * Для API возвращает {@code 413 ProblemDetail}, для страницы — кабинет с сообщением.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Object handle(MaxUploadSizeExceededException exception, HttpServletRequest request,
            Authentication authentication) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, MESSAGE);
        detail.setTitle("Файл слишком большой");
        if (request.getRequestURI().startsWith("/api/")) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(detail);
        }
        ModelAndView view = new ModelAndView("app");
        DashboardView dashboard = dashboardService.load();
        view.addObject("username", authentication == null ? "" : authentication.getName());
        view.addObject("dashboard", dashboard);
        view.addObject("dashboardJson", InlineJson.write(dashboard));
        view.addObject("uploadError", MESSAGE);
        view.setStatus(HttpStatus.PAYLOAD_TOO_LARGE);
        return view;
    }
}
