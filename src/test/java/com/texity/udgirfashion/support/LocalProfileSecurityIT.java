package com.texity.udgirfashion.support;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Starts the app with the "local" profile, where the open chain and the JWT chain must work side by side. */
@ActiveProfiles("local")
class LocalProfileSecurityIT extends IntegrationTest {

    @Test
    void imageEndpointsAndSwaggerAreOpen() throws Exception {
        // No file is sent, so reaching the controller gives a 4xx other than 401/403.
        int upload = doPost("/api/images", null, null).andReturn().getResponse().getStatus();
        org.junit.jupiter.api.Assertions.assertFalse(upload == 401 || upload == 403 || upload == 404, "status " + upload);
        doGet("/v3/api-docs", null).andExpect(status().isOk());
    }

    @Test
    void merchantApiStillNeedsAToken() throws Exception {
        doGet("/api/merchants/me/products", null).andExpect(status().isUnauthorized());
        doGet("/api/merchants/me/products", merchantA).andExpect(status().isOk());
    }

    @Test
    void devTokenIsAvailable() throws Exception {
        doPost("/api/dev/token", null, Map.of("userId", 1, "role", "ADMIN")).andExpect(status().isOk());
    }
}
