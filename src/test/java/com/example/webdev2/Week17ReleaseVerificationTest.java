package com.example.webdev2;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Release readiness tests verifying the public {@code /api/health} probe,
 * secret-free status response, port-agnostic same-origin {@code config.js},
 * and continued protection of authenticated endpoints.
 */
@SpringBootTest
@DisplayName("Week 17 — F5 Release Readiness & Health Probe Tests")
class Week17ReleaseVerificationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setupMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @Test
    @DisplayName("REL-1: GET /api/health succeeds anonymously with UP status and zero internal leaks")
    void healthProbeReturnsUpWithoutInternalDetails() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"))
                .andExpect(content().string(not(containsString("jdbc:"))))
                .andExpect(content().string(not(containsString("vetclinic_app"))))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    @DisplayName("REL-2: GET /config.js uses port-agnostic same-origin configuration for packaged deployment")
    void configJsSupportsPortAgnosticSameOrigin() throws Exception {
        mockMvc.perform(get("/config.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("devStaticPorts")))
                .andExpect(content().string(containsString("isSameOriginHosted")));
    }

    @Test
    @DisplayName("REL-3: Protected API endpoints remain 401 Unauthorized when anonymous")
    void protectedEndpointsRemainGuarded() throws Exception {
        mockMvc.perform(get("/api/pets"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }
}
