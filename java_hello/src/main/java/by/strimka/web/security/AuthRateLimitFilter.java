package by.strimka.web.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Ограничивает частоту {@code POST /login} и {@code POST /register} по адресу клиента.
 * При превышении лимита возвращает {@code 429} с {@code Retry-After} и не проверяет данные.
 */
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LogManager.getLogger(AuthRateLimitFilter.class);

    private static final String LOGIN_PATH = "/login";
    private static final String REGISTER_PATH = "/register";
    private static final String POST = "POST";
    private static final String UNKNOWN_ADDRESS = "unknown";
    private static final String LIMIT_MESSAGE = "Слишком много попыток. Повторите позже.";

    private final AuthRateLimiter limiter;
    private final AuthRateLimitProperties properties;

    /**
     * Создаёт фильтр поверх счётчика и настроек лимитов.
     */
    public AuthRateLimitFilter(AuthRateLimiter limiter, AuthRateLimitProperties properties) {
        this.limiter = limiter;
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!POST.equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        return !LOGIN_PATH.equals(path) && !REGISTER_PATH.equals(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        AuthRateLimitProperties.Policy policy = LOGIN_PATH.equals(path)
                ? properties.login()
                : properties.register();
        String client = clientAddress(request);
        String key = path + "|" + client;
        if (limiter.tryAcquire(key, policy.maxRequests(), policy.window())) {
            chain.doFilter(request, response);
            return;
        }
        long retryAfter = Math.max(1L, limiter.retryAfterSeconds(key));
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
        log.warn("Превышен лимит запросов {} с адреса {}: ответ 429", path, client);
        response.sendError(HttpStatus.TOO_MANY_REQUESTS.value(), LIMIT_MESSAGE);
    }

    private static String clientAddress(HttpServletRequest request) {
        String address = request.getRemoteAddr();
        return address == null || address.isBlank() ? UNKNOWN_ADDRESS : address;
    }
}
