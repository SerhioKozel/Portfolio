package by.strimka.web.config;

import by.strimka.evaluation.TeamEvaluator;
import by.strimka.report.ReportCalculator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Бины домена, которые не являются Spring-компонентами.
 */
@Configuration
public class WebConfig {

    /**
     * Пул расчёта создаётся один раз на приложение и закрывается при остановке.
     */
    @Bean(destroyMethod = "close")
    public TeamEvaluator teamEvaluator() {
        return new TeamEvaluator();
    }

    /**
     * Адаптер калькулятора: REST использует тот же расчёт, что и CLI.
     */
    @Bean
    public ReportCalculator reportCalculator(TeamEvaluator evaluator) {
        return evaluator::evaluateAll;
    }
}
