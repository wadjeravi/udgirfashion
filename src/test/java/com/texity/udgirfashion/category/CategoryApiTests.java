package com.texity.udgirfashion.category;

import com.texity.udgirfashion.user.AppUser;
import com.texity.udgirfashion.user.AppUserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"auth.admin-phone=9000000001", "auth.admin-password=first-admin-pass"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CategoryApiTests {

    private static final String ADMIN_PHONE = "9000000001";
    private static final String PASSWORD = "first-admin-pass";

    @Autowired
    private MockMvc mvc;
    @Autowired
    private CategoryRepository categories;
    @Autowired
    private AppUserRepository users;

    @BeforeEach
    void reset() {
        categories.deleteAll();
        setAdmin(AppUser.ROLE_ADMIN, AppUser.STATUS_ACTIVE);
    }

    @Test
    void adminAddsEditsAndHidesACategory() throws Exception {
        long admin = login();
        send(post("/api/admin/categories"), admin, "{\"name\":\"Kids Wear\",\"sortOrder\":2}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.slug").value("kids-wear"));
        String saree = send(post("/api/admin/categories"), admin,
                "{\"name\":\"Saree\",\"nameMr\":\"साडी\",\"slug\":\"saree\",\"sortOrder\":1}")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        mvc.perform(get("/api/categories")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].slug").value(contains("saree", "kids-wear")))
                .andExpect(jsonPath("$[0].nameMr").value("साडी"));

        Integer id = JsonPath.read(saree, "$.id");
        send(put("/api/admin/categories/" + id), admin, "{\"name\":\"Sarees\",\"sortOrder\":1,\"active\":false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sarees"))
                .andExpect(jsonPath("$.slug").value("saree"));
        assertThat(categories.findById(id.longValue()).orElseThrow().getUpdatedBy()).isEqualTo(admin);
        mvc.perform(get("/api/categories")).andExpect(jsonPath("$[*].slug").value(contains("kids-wear")));
        mvc.perform(get("/api/admin/categories").param("adminId", String.valueOf(admin)))
                .andExpect(jsonPath("$[*].slug").value(contains("saree", "kids-wear")));
    }

    @Test
    void badInputIsRejectedWithAMessage() throws Exception {
        long admin = login();
        String saree = "{\"name\":\"Saree\",\"sortOrder\":1}";
        send(post("/api/admin/categories"), admin, saree).andExpect(status().isCreated());
        send(post("/api/admin/categories"), admin, saree).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A category with slug 'saree' already exists"));
        send(post("/api/admin/categories"), admin, "{\"name\":\" \",\"sortOrder\":1}")
                .andExpect(status().isBadRequest());
        send(post("/api/admin/categories"), admin, "{\"name\":\"साडी\",\"sortOrder\":1}")
                .andExpect(status().isBadRequest());
        send(put("/api/admin/categories/999999"), admin, "{\"name\":\"X\",\"sortOrder\":1,\"active\":true}")
                .andExpect(status().isNotFound());
    }

    @Test
    void adminApiNeedsAnActiveAdmin() throws Exception {
        String body = "{\"name\":\"Saree\",\"sortOrder\":1}";
        mvc.perform(post("/api/admin/categories").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The adminId param is required"));
        mvc.perform(post("/api/admin/categories").param("adminId", "abc")
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        send(post("/api/admin/categories"), 999999L, body).andExpect(status().isForbidden());

        long admin = login();
        setAdmin("CUSTOMER", AppUser.STATUS_ACTIVE);
        send(post("/api/admin/categories"), admin, body).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("User " + admin + " is not an active admin"));
        tryLogin(PASSWORD).andExpect(status().isUnauthorized());

        setAdmin(AppUser.ROLE_ADMIN, "InACTIVE");
        send(post("/api/admin/categories"), admin, body).andExpect(status().isForbidden());
        tryLogin(PASSWORD).andExpect(status().isUnauthorized());
        assertThat(categories.count()).isZero();
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        tryLogin("wrong-password").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Wrong phone number or password"));
    }

    @Test
    void otherEndpointsAreBlockedOutsideLocal() throws Exception {
        mvc.perform(get("/api/images/x")).andExpect(status().isForbidden());
    }

    private void setAdmin(String role, String status) {
        AppUser admin = users.findByPhone(ADMIN_PHONE).orElseThrow();
        admin.setRole(role);
        admin.setStatus(status);
        users.save(admin);
    }

    private ResultActions tryLogin(String password) throws Exception {
        return mvc.perform(post("/api/auth/admin/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"" + ADMIN_PHONE + "\",\"password\":\"" + password + "\"}"));
    }

    private long login() throws Exception {
        Number id = JsonPath.read(tryLogin(PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.adminId");
        return id.longValue();
    }

    private ResultActions send(MockHttpServletRequestBuilder request, long adminId, String body) throws Exception {
        return mvc.perform(request.param("adminId", String.valueOf(adminId))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
