package com.texity.udgirfashion.support;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Starts the app with the "local" profile, where the open chain and the API chain must work side by side. */
@ActiveProfiles("local")
@TestPropertySource(properties = {"app.local-user.merchant-user-id=2", "app.local-user.admin-user-id=1"})
class LocalProfileSecurityIT extends IntegrationTest {

    @Test
    void imageEndpointsAndSwaggerAreOpen() throws Exception {
        // No file is sent, so reaching the controller gives a 4xx other than 401/403.
        int upload = doPost("/api/images", null, null).andReturn().getResponse().getStatus();
        org.junit.jupiter.api.Assertions.assertFalse(upload == 401 || upload == 403 || upload == 404, "status " + upload);
        doGet("/v3/api-docs", null).andExpect(status().isOk());
    }

    @Test
    void merchantAndAdminApisWorkWithoutLogin() throws Exception {
        long id = createProduct(null, kurta());
        doGet("/api/merchants/me/products/" + id, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.merchantId").value((int) MERCHANT_A));
        doGet("/api/admin/products", null).andExpect(status().isOk());
    }

    @Test
    void swaggerHasNoAuthorizeButton() throws Exception {
        doGet("/v3/api-docs", null).andExpect(jsonPath("$.security").doesNotExist())
                .andExpect(jsonPath("$.components.securitySchemes").doesNotExist());
    }
}
