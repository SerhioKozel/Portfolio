package by.strimka.metrics;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
@Epic("Калькулятор качества")
@Feature("Метрики")
class MetricCodeTest {

    @Test
    @DisplayName("Название метрики берётся из аннотации")
    void title_returnsAnnotationValue() {
        assertEquals("MTTR", MetricCode.MTTR.title());
    }
}
