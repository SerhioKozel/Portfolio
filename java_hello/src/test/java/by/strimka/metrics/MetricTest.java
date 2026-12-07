package by.strimka.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
@Epic("Калькулятор качества")
@Feature("Метрики")
class MetricTest {

    @Test
    @DisplayName("Вес метрики 0 недопустим: сообщение содержит значение")
    void constructor_rejectsZeroWeight() {
        Allure.step("Act: метрика с весом 0", step -> {
            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> new Metric(MetricCode.PROD_BUGS_SHARE, Category.QUALITY, 0,
                            MetricLevel.PASSED, 0.0));
            Allure.step("Assert: сообщение о положительном весе", s -> {
                assertEquals("Вес метрики должен быть положительным: 0", exception.getMessage());
            });
        });
    }
}
