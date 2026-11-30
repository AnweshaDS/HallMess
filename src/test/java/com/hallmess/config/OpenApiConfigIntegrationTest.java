package com.hallmess.config;

import com.hallmess.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OpenApiConfigIntegrationTest extends AbstractIntegrationTest {

    @Test
    void apiDocs_areOpenWithoutLogin_andDeclareTheJwtBearerScheme() throws Exception {
        String docs = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Ignore whitespace so the check does not depend on how the JSON is formatted.
        String compact = docs.replaceAll("\\s", "");
        assertThat(compact).contains("\"securitySchemes\"", "\"bearerAuth\"", "\"scheme\":\"bearer\"",
                "\"bearerFormat\":\"JWT\"", "\"title\":\"HallMessAPI\"");
        // The auth endpoints and the payment endpoint from the other PRs appear in the documentation.
        assertThat(compact).contains("/api/auth/login", "/api/bills/{id}/payments");
    }
}
