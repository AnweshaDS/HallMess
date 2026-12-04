package com.hallmess.config;

import com.hallmess.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StaticPagesIntegrationTest extends AbstractIntegrationTest {

    @Test
    void staticPagesAreServedWithoutLogin_whileTheApiStillRequiresAToken() throws Exception {
        // The login and register pages, the landing page and the shared files must open without a token,
        // otherwise nobody could ever log in.
        for (String path : List.of("/login.html", "/register.html", "/index.html", "/token.html",
                "/js/api.js", "/css/tokens.css", "/css/auth.css", "/bills.html", "/pay.html", "/css/bills.css", "/admin-users.html", "/css/admin.css")) {
            mockMvc.perform(get(path)).andExpect(status().isOk());
        }

        String loginPage = mockMvc.perform(get("/login.html"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(loginPage).contains("id=\"loginForm\"", "/js/api.js");

        // The data behind the pages is still protected.
        mockMvc.perform(get("/api/bills/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
    }
}
