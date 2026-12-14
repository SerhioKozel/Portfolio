package by.strimka.helpers;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;

/**
 * Подключает фильтры Spring Security к MockMvc. Без этого {@code @WithMockUser}
 * не попадает в цепочку фильтров, и защищённые запросы получают 401.
 */
@TestConfiguration
public class SecurityMvcConfig {

    /**
     * Добавляет к автособранному MockMvc конфигуратор Spring Security для тестов.
     */
    @Bean
    public MockMvcBuilderCustomizer securityMockMvcBuilderCustomizer() {
        return builder -> builder.apply(SecurityMockMvcConfigurers.springSecurity());
    }
}
