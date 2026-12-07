package by.strimka.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
@Epic("Калькулятор качества")
@Feature("Вспомогательные функции")
class UtilsTest {

    @Test
    @DisplayName("Переполнение процента даёт NaN, а не Infinity")
    void ratioPercent_returnsNaN_onOverflow() {
        double value = Utils.ratioPercent(1e307, 1.0);
        assertTrue(Double.isNaN(value));
    }

    @Test
    @DisplayName("Ноль на ноль даёт 0 %, а положительное на ноль — NaN")
    void ratioPercent_handlesZeroDenominator() {
        assertEquals(0.0, Utils.ratioPercent(0, 0));
        assertTrue(Double.isNaN(Utils.ratioPercent(1, 0)));
    }
}
