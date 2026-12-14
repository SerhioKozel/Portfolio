package by.strimka.web.view;

import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class InlineJsonTest {

    @Test
    @DisplayName("Строка с закрывающим тегом не выходит за пределы script")
    void write_escapesScriptBreakout() {
        assertTimeout(HANG_GUARD, () -> {
            String json = InlineJson.write(Map.of(
                    "name", "</script><b>&\u2028\u2029",
                    "count", 2));

            assertFalse(json.contains("</script>"));
            assertFalse(json.contains("<b>"));
            assertFalse(json.contains("&"));
            assertTrue(json.contains("\\u003c/script\\u003e"));
            assertTrue(json.contains("\\u003cb\\u003e"));
            assertTrue(json.contains("\\u0026"));
            assertTrue(json.contains("\\u2028"));
            assertTrue(json.contains("\\u2029"));
            assertTrue(json.startsWith("{"));
        });
    }

    @Test
    @DisplayName("Запись со списком сериализуется в компактный JSON")
    void write_serializesRecordsAndLists() {
        assertTimeout(HANG_GUARD, () -> {
            String json = InlineJson.write(new Sample(List.of("A", "B"), 3));

            assertEquals("{\"names\":[\"A\",\"B\"],\"count\":3}", json);
        });
    }

    private record Sample(List<String> names, int count) {
    }
}
