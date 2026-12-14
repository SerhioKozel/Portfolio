package by.strimka.web.security;

import by.strimka.storage.ApiTokenRecord;
import by.strimka.storage.UserAccount;
import by.strimka.storage.UserRepository;
import by.strimka.web.service.ApiTokenService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Аутентифицирует запросы к {@code /api/**} по заголовку {@code Authorization: Bearer}.
 * Валидный токен действует от имени владельца; недействительный, истёкший или отозванный
 * токен сразу даёт {@code 401 ProblemDetail} и не откатывается к сессии.
 */
public class ApiTokenAuthenticationFilter extends OncePerRequestFilter {

    /**
     * Атрибут запроса: запрос аутентифицирован валидным Bearer-токеном. По нему
     * CSRF-защита пропускает изменяющие запросы без токена.
     */
    public static final String BEARER_AUTHENTICATED_ATTRIBUTE =
            ApiTokenAuthenticationFilter.class.getName() + ".bearerAuthenticated";

    private static final String API_PREFIX = "/api/";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ROLE = "ROLE_USER";

    private final ApiTokenService tokenService;
    private final UserRepository userRepository;
    private final AuthenticationEntryPoint entryPoint;

    /**
     * Создаёт фильтр поверх сервиса токенов и репозитория пользователей.
     */
    public ApiTokenAuthenticationFilter(ApiTokenService tokenService,
            UserRepository userRepository, AuthenticationEntryPoint entryPoint) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
        this.entryPoint = entryPoint;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(API_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            chain.doFilter(request, response);
            return;
        }
        String rawToken = header.substring(BEARER_PREFIX.length()).trim();
        Optional<ApiTokenRecord> token = tokenService.authenticate(rawToken);
        if (token.isEmpty()) {
            reject(request, response);
            return;
        }
        Optional<UserAccount> owner = userRepository.findById(token.get().userId());
        if (owner.isEmpty()) {
            reject(request, response);
            return;
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                owner.get().username(), null, List.of(new SimpleGrantedAuthority(ROLE))));
        SecurityContextHolder.setContext(context);
        request.setAttribute(BEARER_AUTHENTICATED_ATTRIBUTE, Boolean.TRUE);
        chain.doFilter(request, response);
    }

    private void reject(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        entryPoint.commence(request, response,
                new BadCredentialsException("недействительный API-токен"));
    }
}
