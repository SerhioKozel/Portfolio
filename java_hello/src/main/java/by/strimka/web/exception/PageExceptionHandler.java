package by.strimka.web.exception;

import by.strimka.web.controller.PageController;
import by.strimka.web.service.DashboardService;
import by.strimka.web.view.DashboardView;
import by.strimka.web.view.InlineJson;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.ModelAndView;

/**
 * Превращает ошибки загрузки CSV на страницах в сообщения, а не в JSON.
 * Действует только для контроллера кабинета.
 */
@ControllerAdvice(assignableTypes = PageController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PageExceptionHandler {

    private final DashboardService dashboardService;

    /**
     * Создаёт совет с сервисом дашборда, чтобы страница ошибки оставалась полной.
     */
    public PageExceptionHandler(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * Отсутствие обязательной части file — страница с сообщением и кодом 400.
     */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ModelAndView missingPart(MissingServletRequestPartException exception, Authentication authentication) {
        ModelAndView view = new ModelAndView("app");
        DashboardView dashboard = dashboardService.load();
        view.addObject("username", authentication == null ? "" : authentication.getName());
        view.addObject("dashboard", dashboard);
        view.addObject("dashboardJson", InlineJson.write(dashboard));
        view.addObject("uploadError", "выберите файл CSV");
        view.setStatus(HttpStatus.BAD_REQUEST);
        return view;
    }
}
