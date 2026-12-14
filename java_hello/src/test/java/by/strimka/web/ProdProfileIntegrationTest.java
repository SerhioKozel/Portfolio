package by.strimka.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import by.strimka.helpers.PostgresIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

@Tag("integration")
@SpringBootTest
@ActiveProfiles("prod")
class ProdProfileIntegrationTest extends PostgresIntegrationTest {

    @Autowired
    private Environment environment;

    @Test
    @DisplayName("В профиле prod cookie сессии передаётся только по HTTPS")
    void prodProfile_cookieIsSecure() {
        assertTrue(environment.getProperty("server.servlet.session.cookie.secure", Boolean.class));
        assertEquals("prod", String.join(",", environment.getActiveProfiles()));
    }
}
