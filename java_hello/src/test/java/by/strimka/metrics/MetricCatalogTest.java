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
class MetricCatalogTest {

    @Test
    @DisplayName("Суммарный вес считается отдельно по категориям: DORA 8, качество 4")
    void totalWeight_sumsByCategory() {
        assertEquals(8, MetricCatalog.totalWeight(Category.DORA));
        assertEquals(4, MetricCatalog.totalWeight(Category.QUALITY));
    }

    @Test
    @DisplayName("Каталог содержит восемь метрик")
    void all_returnsAllDefinitions() {
        assertEquals(8, MetricCatalog.all().size());
    }

    @Test
    @DisplayName("get возвращает категорию и вес метрики")
    void get_returnsDefinition() {
        MetricCatalog.Definition definition = MetricCatalog.get(MetricCode.MTTR);
        assertEquals(Category.DORA, definition.category());
        assertEquals(2, definition.weight());
    }
}
