package by.strimka.web.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.servlet.FilterChain;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@Tag("unit")
class AuthRateLimitFilterTest {

    private static final Duration WINDOW = Duration.ofMinutes(1);
    private static final String ADDRESS = "198.51.100.20";

    @Test
    @DisplayName("Блокирует повторный вход после лимита")
    void login_blocksAfterLimit() throws Exception {
        AuthRateLimitFilter filter = filter(1, 10);
        AtomicInteger calls = new AtomicInteger();

        assertEquals(200, perform(filter, "POST", "/login", ADDRESS, calls));
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/login", ADDRESS), blocked, chain(calls));

        assertEquals(429, blocked.getStatus());
        assertEquals(1, calls.get());
        assertNotNull(blocked.getHeader("Retry-After"));
        assertEquals("Слишком много попыток. Повторите позже.", blocked.getErrorMessage());
    }

    @Test
    @DisplayName("Блокирует регистрацию после отдельного лимита")
    void register_blocksAfterLimit() throws Exception {
        AuthRateLimitFilter filter = filter(5, 2);
        AtomicInteger calls = new AtomicInteger();

        assertEquals(200, perform(filter, "POST", "/register", ADDRESS, calls));
        assertEquals(200, perform(filter, "POST", "/register", ADDRESS, calls));
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/register", ADDRESS), blocked, chain(calls));

        assertEquals(429, blocked.getStatus());
        assertEquals(2, calls.get());
    }

    @Test
    @DisplayName("Не ограничивает GET и чужие пути")
    void otherRequests_areNotLimited() throws Exception {
        AuthRateLimitFilter filter = filter(1, 1);
        AtomicInteger calls = new AtomicInteger();

        assertEquals(200, perform(filter, "GET", "/login", ADDRESS, calls));
        assertEquals(200, perform(filter, "GET", "/login", ADDRESS, calls));
        assertEquals(200, perform(filter, "POST", "/api/v1/reports", ADDRESS, calls));
        assertEquals(200, perform(filter, "POST", "/api/v1/reports", ADDRESS, calls));
        assertEquals(4, calls.get());
    }

    @Test
    @DisplayName("Разные адреса не делят лимит")
    void differentAddresses_areIndependent() throws Exception {
        AuthRateLimitFilter filter = filter(1, 1);
        AtomicInteger calls = new AtomicInteger();

        assertEquals(200, perform(filter, "POST", "/login", ADDRESS, calls));
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/login", ADDRESS), blocked, chain(calls));
        assertEquals(429, blocked.getStatus());

        assertEquals(200, perform(filter, "POST", "/login", "203.0.113.9", calls));
        assertEquals(2, calls.get());
    }

    @Test
    @DisplayName("Запрос без адреса клиента получает общий ключ")
    void missingAddress_usesSharedKey() throws Exception {
        AuthRateLimitFilter filter = filter(1, 1);
        AtomicInteger calls = new AtomicInteger();

        assertEquals(200, perform(filter, "POST", "/login", null, calls));
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        filter.doFilter(request("POST", "/login", null), blocked, chain(calls));

        assertEquals(429, blocked.getStatus());
        assertTrue(blocked.getHeader("Retry-After").matches("\\d+"));
    }

    private static AuthRateLimitFilter filter(int loginLimit, int registerLimit) {
        return new AuthRateLimitFilter(new AuthRateLimiter(), new AuthRateLimitProperties(
                new AuthRateLimitProperties.Policy(loginLimit, WINDOW),
                new AuthRateLimitProperties.Policy(registerLimit, WINDOW)));
    }

    private static int perform(AuthRateLimitFilter filter, String method, String path, String address,
            AtomicInteger calls) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request(method, path, address), response, chain(calls));
        return response.getStatus();
    }

    private static MockHttpServletRequest request(String method, String path, String address) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr(address);
        return request;
    }

    private static FilterChain chain(AtomicInteger calls) {
        return (request, response) -> calls.incrementAndGet();
    }
}
