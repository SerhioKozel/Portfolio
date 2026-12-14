package by.strimka.web.view;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Objects;

/**
 * Сериализация данных для встроенного блока {@code <script type="application/json">}.
 * Символы, которыми можно закрыть тег или разорвать JavaScript, заменяются на шестнадцатеричные
 * escape-последовательности: значение остаётся корректным JSON, но не может выйти за пределы
 * своего блока.
 */
public final class InlineJson {

    // Настройка по умолчанию: модели состоят из записей, списков и чисел.
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private InlineJson() {
    }

    /**
     * Превращает значение в безопасную строку JSON для вставки на страницу.
     */
    public static String write(Object value) {
        Objects.requireNonNull(value, "value");
        try {
            return escape(MAPPER.writeValueAsString(value));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("не удалось сериализовать данные страницы", exception);
        }
    }

    private static String escape(String json) {
        StringBuilder escaped = new StringBuilder(json.length());
        for (int index = 0; index < json.length(); index++) {
            char symbol = json.charAt(index);
            switch (symbol) {
                case '<' -> escaped.append("\\u003c");
                case '>' -> escaped.append("\\u003e");
                case '&' -> escaped.append("\\u0026");
                case '\u2028' -> escaped.append("\\u2028");
                case '\u2029' -> escaped.append("\\u2029");
                default -> escaped.append(symbol);
            }
        }
        return escaped.toString();
    }
}
