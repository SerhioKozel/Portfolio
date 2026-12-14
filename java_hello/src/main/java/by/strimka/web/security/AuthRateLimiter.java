package by.strimka.web.security;

import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Счётчик попыток с фиксированным окном времени. Состояние хранится в экземпляре,
 * поэтому счётчики не переживают перезапуск и не синхронизируются между процессами.
 */
public class AuthRateLimiter {

    private static final int MAX_ENTRIES = 10_000;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final LongSupplier nanoClock;

    /**
     * Создаёт счётчик с системными монотонными часами.
     */
    public AuthRateLimiter() {
        this(System::nanoTime);
    }

    AuthRateLimiter(LongSupplier nanoClock) {
        this.nanoClock = nanoClock;
    }

    /**
     * Учитывает попытку для ключа и сообщает, укладывается ли она в лимит.
     *
     * @param key ключ ограничения, например путь и адрес клиента
     * @param maxRequests максимальное число попыток за окно
     * @param window длительность окна
     * @return {@code true}, если попытка разрешена
     */
    public boolean tryAcquire(String key, int maxRequests, Duration window) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(window, "window");
        if (maxRequests < 1) {
            throw new IllegalArgumentException("maxRequests должен быть больше нуля");
        }
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window должен быть положительным");
        }
        long now = nanoClock.getAsLong();
        long expiresAt = now + window.toNanos();
        Window updated = windows.compute(key, (ignored, current) -> {
            if (current == null || now >= current.expiresAt()) {
                return new Window(expiresAt, 1);
            }
            return new Window(current.expiresAt(), current.count() + 1);
        });
        if (windows.size() > MAX_ENTRIES) {
            evictExpired(now);
        }
        return updated.count() <= maxRequests;
    }

    /**
     * Возвращает округлённое вверх число секунд до конца окна для ключа.
     *
     * @param key ключ ограничения
     * @return секунды до сброса окна или {@code 0}, если окно уже свободно
     */
    public long retryAfterSeconds(String key) {
        Window current = windows.get(key);
        if (current == null) {
            return 0;
        }
        long remaining = current.expiresAt() - nanoClock.getAsLong();
        return remaining <= 0 ? 0 : Math.ceilDiv(remaining, NANOS_PER_SECOND);
    }

    int trackedKeys() {
        return windows.size();
    }

    private void evictExpired(long now) {
        windows.entrySet().removeIf(entry -> now >= entry.getValue().expiresAt());
    }

    private record Window(long expiresAt, int count) {
    }
}
