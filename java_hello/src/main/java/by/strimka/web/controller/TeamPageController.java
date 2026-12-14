package by.strimka.web.controller;

import by.strimka.web.service.DashboardService;
import by.strimka.web.view.InlineJson;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.ModelAndView;

/**
 * Страница сохранённой команды с графиками и точными значениями метрик.
 */
@Controller
public class TeamPageController {

    private final DashboardService dashboardService;

    /**
     * Создаёт контроллер с сервисом дашборда.
     */
    public TeamPageController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /**
     * Показывает команду или страницу 404, если команды нет.
     */
    @GetMapping("/app/teams/{id}")
    public ModelAndView team(@PathVariable("id") long id, Authentication authentication) {
        return dashboardService.findTeam(id)
                .map(team -> new ModelAndView("team",
                        Map.of("username", authentication.getName(),
                                "team", team,
                                "teamJson", InlineJson.write(team))))
                .orElseGet(TeamPageController::notFound);
    }

    private static ModelAndView notFound() {
        return new ModelAndView("error",
                Map.of("status", HttpStatus.NOT_FOUND.value(), "message", "Команда не найдена"),
                HttpStatus.NOT_FOUND);
    }
}
