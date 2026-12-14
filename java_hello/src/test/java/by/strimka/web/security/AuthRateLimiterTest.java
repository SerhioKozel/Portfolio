package by.strimka.web.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class AuthRateLimiterTest {

    private static final Duration MINUTE = Duration.ofMinutes(1);

    private final AtomicLong nanos = new AtomicLong();
    private final AuthRateLimiter limiter = new AuthRateLimiter(nanos::get);

    @Test
    @DisplayName("Пропускает попытки до лимита и блокирует следующую")
    void tryAcquire_blocksAfterLimit() {
        assertTrue(limiter.tryAcquire("login|first", 2, MINUTE));
        assertTrue(limiter.tryAcquire("login|first", 2, MINUTE));
        assertFalse(limiter.tryAcquire("login|first", 2, MINUTE));
    }

    @Test
    @DisplayName("Сбрасывает счётчик после окончания окна")
    void tryAcquire_resetsAfterWindow() {
        assertTrue(limiter.tryAcquire("login|second", 1, MINUTE));
        assertFalse(limiter.tryAcquire("login|second", 1, MINUTE));

        nanos.addAndGet(MINUTE.toNanos() + 1);

        assertTrue(limiter.tryAcquire("login|second", 1, MINUTE));
    }

    @Test
    @DisplayName("Считает разные ключи независимо")
    void tryAcquire_keepsKeysIndependent() {
        assertTrue(limiter.tryAcquire("login|one", 1, MINUTE));
        assertFalse(limiter.tryAcquire("login|one", 1, MINUTE));
        assertTrue(limiter.tryAcquire("login|two", 1, MINUTE));
        assertTrue(limiter.tryAcquire("register|one", 1, MINUTE));
    }

    @Test
    @DisplayName("Возвращает число секунд до конца окна")
    void retryAfterSeconds_countsDown() {
        limiter.tryAcquire("login|third", 1, MINUTE);
        assertEquals(60, limiter.retryAfterSeconds("login|third"));

        nanos.addAndGet(Duration.ofSeconds(30).toNanos());
        assertEquals(30, limiter.retryAfterSeconds("login|third"));

        nanos.addAndGet(Duration.ofSeconds(30).toNanos());
        assertEquals(0, limiter.retryAfterSeconds("login|third"));
        assertEquals(0, limiter.retryAfterSeconds("unknown"));
    }

    @Test
    @DisplayName("Удаляет просроченные записи при переполнении карты")
    void tryAcquire_evictsExpiredKeys() {
        Duration shortWindow = Duration.ofSeconds(1);
        for (int index = 0; index < 10_001; index++) {
            limiter.tryAcquire("key-" + index, 1, shortWindow);
        }
        assertEquals(10_001, limiter.trackedKeys());

        nanos.addAndGet(Duration.ofSeconds(2).toNanos());

        assertTrue(limiter.tryAcquire("new-key", 1, shortWindow));
        assertEquals(1, limiter.trackedKeys());
    }

    @Test
    @DisplayName("Отклоняет неположительные лимит и окно")
    void tryAcquire_validatesParameters() {
        assertThrows(IllegalArgumentException.class,
                () -> limiter.tryAcquire("login|fourth", 0, MINUTE));
        assertThrows(IllegalArgumentException.class,
                () -> limiter.tryAcquire("login|fourth", 1, Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> limiter.tryAcquire("login|fourth", 1, Duration.ofSeconds(-1)));
    }
}
