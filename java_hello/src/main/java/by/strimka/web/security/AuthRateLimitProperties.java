package by.strimka.web.security;

import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Настройки ограничения частоты для входа и регистрации.
 */
@ConfigurationProperties(prefix = "app.security.rate-limit")
public record AuthRateLimitProperties(Policy login, Policy register) {

    /**
     * Проверяет, что оба окна заданы.
     */
    public AuthRateLimitProperties {
        Objects.requireNonNull(login, "login");
        Objects.requireNonNull(register, "register");
    }

    /**
     * Параметры одного окна: число попыток и длительность.
     */
    public record Policy(int maxRequests, Duration window) {

        /**
         * Проверяет положительные значения лимита и окна.
         */
        public Policy {
            if (maxRequests < 1) {
                throw new IllegalArgumentException("max-requests должен быть больше нуля");
            }
            if (window == null || window.isZero() || window.isNegative()) {
                throw new IllegalArgumentException("window должен быть положительным");
            }
        }
    }
}
