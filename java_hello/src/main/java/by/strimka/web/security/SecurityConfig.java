package by.strimka.web.security;

import by.strimka.storage.UserRepository;
import by.strimka.web.service.ApiTokenService;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Настраивает сессионную авторизацию: form login, выход и защиту маршрутов.
 * Документация API, проверка доступности и страницы входа остаются открытыми.
 */
@Configuration
@EnableWebSecurity
@EnableConfigurationProperties(AuthRateLimitProperties.class)
public class SecurityConfig {

    private static final String[] PUBLIC_PATHS = {
            "/login",
            "/register",
            "/css/**",
            "/dist/**",
            "/error",
            "/api/v1/health",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html"
    };

    /**
     * Кодировщик паролей BCrypt. Используется и при регистрации, и при проверке входа.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Общий счётчик попыток входа и регистрации: состояние живёт в одном экземпляре.
     */
    @Bean
    public AuthRateLimiter authRateLimiter() {
        return new AuthRateLimiter();
    }

    /**
     * Цепочка управления токенами: только сессия, Bearer-фильтр к этим путям не подключён,
     * поэтому украденный токен не может выпустить новый. CSRF остаётся включённым.
     */
    @Bean
    @Order(1)
    public SecurityFilterChain tokenManagementFilterChain(HttpSecurity http) throws Exception {
        RestAuthenticationEntryPoint restEntryPoint = new RestAuthenticationEntryPoint();
        http
                .securityMatcher("/api/v1/tokens/**")
                .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(restEntryPoint)
                        .accessDeniedHandler(new RestAccessDeniedHandler()))
                // Запрос с заголовком авторизации и без сессии отклоняется проверкой
                // доступа с 401. CSRF для него не проверяем: иначе гостю с Bearer
                // пришёл бы 403 вместо 401. Сессионные запросы по-прежнему требуют CSRF.
                .csrf(csrf -> csrf.ignoringRequestMatchers(request ->
                        request.getHeader(HttpHeaders.AUTHORIZATION) != null
                                && SecurityContextHolder.getContext().getAuthentication() == null));
        return http.build();
    }

    /**
     * Цепочка фильтров: вход по форме, выход POST, CSRF включён. Валидный Bearer-токен
     * на {@code /api/**} аутентифицирует запрос без сессии и без CSRF.
     */
    @Bean
    @Order(2)
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ApiTokenService tokenService,
            UserRepository userRepository, AuthRateLimiter authRateLimiter,
            AuthRateLimitProperties rateLimitProperties) throws Exception {
        RestAuthenticationEntryPoint restEntryPoint = new RestAuthenticationEntryPoint();
        PathAwareAuthenticationEntryPoint authenticationEntryPoint =
                new PathAwareAuthenticationEntryPoint(restEntryPoint);
        PathAwareAccessDeniedHandler accessDeniedHandler =
                new PathAwareAccessDeniedHandler(new RestAccessDeniedHandler());
        PathPatternRequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        ApiTokenAuthenticationFilter apiTokenFilter = new ApiTokenAuthenticationFilter(
                tokenService, userRepository, restEntryPoint);
        AuthRateLimitFilter rateLimitFilter = new AuthRateLimitFilter(authRateLimiter, rateLimitProperties);
        http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated())
                // Обработчик ошибок объявлен до formLogin: правило для API должно
                // проверяться раньше, чем правило входа по заголовку Accept.
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .defaultAuthenticationEntryPointFor(restEntryPoint, api)
                        .accessDeniedHandler(accessDeniedHandler))
                // CSRF требуется только для запросов, аутентифицированных сессией:
                // Bearer-токен передаётся явно и подделки с чужого сайта не боится.
                .csrf(csrf -> csrf.ignoringRequestMatchers(request -> Boolean.TRUE.equals(
                        request.getAttribute(ApiTokenAuthenticationFilter.BEARER_AUTHENTICATED_ATTRIBUTE))))
                .addFilterBefore(rateLimitFilter, CsrfFilter.class)
                .addFilterBefore(apiTokenFilter, CsrfFilter.class)
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/app", false)
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .permitAll());
        return http.build();
    }
}
