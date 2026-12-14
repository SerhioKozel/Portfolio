package by.strimka.web;

import static by.strimka.helpers.CsvFixtures.VALID_ROW;
import static by.strimka.helpers.CsvFixtures.csv;
import static by.strimka.helpers.TestTimeouts.HANG_GUARD;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.strimka.helpers.LogCapture;
import by.strimka.helpers.PostgresIntegrationTest;
import by.strimka.helpers.SecurityMvcConfig;
import by.strimka.report.ReportCalculator;
import by.strimka.web.exception.ApiExceptionHandler;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import({ReportApiFailureTest.FailingCalculatorConfig.class, SecurityMvcConfig.class})
class ReportApiFailureTest extends PostgresIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Непредвиденная ошибка расчёта возвращает 500 без внутренних деталей")
    void create_returnsInternalError_withoutDetails() {
        assertTimeoutPreemptively(HANG_GUARD, () -> {
            try (LogCapture capture = LogCapture.attach(ApiExceptionHandler.class.getName())) {
                String body = mockMvc
                        .perform(multipart("/api/v1/reports")
                                .file(new MockMultipartFile("file", "data.csv", "text/csv",
                                        csv(VALID_ROW).getBytes(StandardCharsets.UTF_8)))
                                .with(csrf()).with(user("tester")))
                        .andExpect(status().isInternalServerError())
                        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                        .andExpect(jsonPath("$.detail").value("внутренняя ошибка сервиса"))
                        .andReturn().getResponse().getContentAsString();
                assertFalse(body.contains("секретная деталь"));
                assertFalse(body.contains("java.lang"));
                assertTrue(capture.messages().contains("внутренняя ошибка REST-запроса"));
            }
        });
    }

    @TestConfiguration
    static class FailingCalculatorConfig {

        @Bean
        @Primary
        ReportCalculator failingCalculator() {
            return records -> {
                throw new IllegalStateException("секретная деталь");
            };
        }
    }
}
