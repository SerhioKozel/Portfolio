package by.strimka.web.controller;

import by.strimka.web.dto.InputErrorDto;
import by.strimka.web.exception.InvalidCsvDataException;
import by.strimka.web.service.Calculation;
import by.strimka.web.service.DashboardService;
import by.strimka.web.service.ReportImportService;
import by.strimka.web.view.DashboardView;
import by.strimka.web.view.InlineJson;
import java.io.IOException;
import java.io.InputStream;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Страницы кабинета: дашборд по сохранённым данным и загрузка CSV.
 */
@Controller
public class PageController {

    private final ReportImportService reportService;
    private final DashboardService dashboardService;

    /**
     * Создаёт контроллер с общим импортом отчёта и сервисом дашборда.
     */
    public PageController(ReportImportService reportService, DashboardService dashboardService) {
        this.reportService = reportService;
        this.dashboardService = dashboardService;
    }

    /**
     * Корень приложения ведёт в кабинет.
     */
    @GetMapping("/")
    public String root() {
        return "redirect:/app";
    }

    /**
     * Показывает дашборд и форму загрузки.
     */
    @GetMapping("/app")
    public String app(Authentication authentication, Model model) {
        DashboardView dashboard = dashboardService.load();
        model.addAttribute("username", authentication.getName());
        model.addAttribute("dashboard", dashboard);
        model.addAttribute("dashboardJson", InlineJson.write(dashboard));
        return "app";
    }

    /**
     * Принимает CSV и сохраняет принятые команды. Успешный импорт перенаправляет
     * на дашборд, частичный и отклонённый показывают ошибки на той же странице.
     */
    @PostMapping("/app/reports")
    public ModelAndView report(@RequestPart("file") MultipartFile file, Authentication authentication,
                               RedirectAttributes redirect) {
        try (InputStream stream = file.getInputStream()) {
            Calculation calculation = reportService.importReport(stream);
            if (calculation.errors().isEmpty() && calculation.excludedTeams().isEmpty()) {
                redirect.addFlashAttribute("notice", "Данные сохранены");
                return new ModelAndView("redirect:/app");
            }
            ModelAndView view = page(authentication, HttpStatus.OK, "Данные сохранены частично");
            view.addObject("errors", calculation.errors().stream().map(InputErrorDto::from).toList());
            view.addObject("excludedTeams", calculation.excludedTeams());
            return view;
        } catch (IOException exception) {
            return page(authentication, HttpStatus.BAD_REQUEST, "файл не читается");
        } catch (InvalidCsvDataException exception) {
            ModelAndView view = page(authentication, HttpStatus.BAD_REQUEST, "входные данные отклонены");
            view.addObject("errors", exception.errors().stream().map(InputErrorDto::from).toList());
            return view;
        }
    }

    private ModelAndView page(Authentication authentication, HttpStatus status, String uploadError) {
        ModelAndView view = new ModelAndView("app");
        DashboardView dashboard = dashboardService.load();
        view.addObject("username", authentication.getName());
        view.addObject("dashboard", dashboard);
        view.addObject("dashboardJson", InlineJson.write(dashboard));
        view.addObject("uploadError", uploadError);
        view.setStatus(status);
        return view;
    }
}
