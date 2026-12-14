package by.strimka.web.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Схемы безопасности OpenAPI: сессия браузера и API-токен в заголовке Authorization.
 */
@Configuration
public class OpenApiConfig {

    /**
     * Добавляет схемы sessionAuth и bearerAuth ко всем операциям, которые их требуют.
     */
    @Bean
    public OpenAPI securitySchemes() {
        SecurityScheme session = new SecurityScheme()
                .type(SecurityScheme.Type.APIKEY)
                .in(SecurityScheme.In.COOKIE)
                .name("JSESSIONID")
                .description("Сессия после входа по форме; изменяющие запросы требуют CSRF-токен");
        SecurityScheme bearer = new SecurityScheme()
                .type(SecurityScheme.Type.HTTP)
                .scheme("bearer")
                .bearerFormat("mtr_<32 байта base64url>")
                .description("API-токен в заголовке Authorization: Bearer");
        return new OpenAPI().components(new Components()
                .addSecuritySchemes("sessionAuth", session)
                .addSecuritySchemes("bearerAuth", bearer));
    }
}
