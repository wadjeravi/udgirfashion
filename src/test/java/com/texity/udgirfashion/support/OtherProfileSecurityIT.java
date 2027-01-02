package com.texity.udgirfashion.support;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Outside "local" there is no automatic test user, so protected APIs stay closed. */
@ActiveProfiles(profiles = "prod", inheritProfiles = false)
@TestPropertySource(properties = {"imagekit.public-key=x", "imagekit.private-key=x", "imagekit.url-endpoint=https://ik.imagekit.io/test"})
class OtherProfileSecurityIT extends IntegrationTest {

    @Test
    void protectedApisAreClosed() throws Exception {
        doGet("/api/merchants/me/products", null).andExpect(status().isUnauthorized());
        doGet("/api/admin/products", null).andExpect(status().isUnauthorized());
        doGet("/api/products", null).andExpect(status().isOk());
    }
}
