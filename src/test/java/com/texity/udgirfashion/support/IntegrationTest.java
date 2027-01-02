package com.texity.udgirfashion.support;

import com.jayway.jsonpath.JsonPath;
import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.user.repository.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Full Spring app on a real PostgreSQL 17, schema from Flyway V1. Every test starts from the same data:
 * Merchant A (ACTIVE), B (ACTIVE), C (PENDING), an admin, a customer, and categories Kurtas and Lipstick.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.Fakes.class)
public abstract class IntegrationTest {

    public static final long ADMIN = 1, USER_A = 2, USER_B = 3, USER_C = 4, CUSTOMER = 5;
    public static final long MERCHANT_A = 10, MERCHANT_B = 20, MERCHANT_C = 30;
    public static final long CLOTHING = 100, KURTAS = 101, BEAUTY = 200, LIPSTICK = 201, OLD_CATEGORY = 300;

    @TestConfiguration
    static class Fakes {
        /** Replaces the real ImageKit client everywhere. */
        @Bean
        @Primary
        FakeImageKit fakeImageKit() {
            return new FakeImageKit();
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        var pg = EmbeddedPostgres17.get();
        registry.add("spring.datasource.url", () -> pg.getJdbcUrl("postgres", "postgres"));
        registry.add("spring.datasource.username", () -> "postgres");
        registry.add("spring.datasource.password", () -> "postgres");
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected JdbcClient jdbc;
    @Autowired
    protected ObjectMapper json;
    @Autowired
    protected FakeImageKit imageKit;

    @Autowired
    protected AppUserRepository users;

    /** User ids to call the APIs as. */
    protected String admin, merchantA, merchantB, merchantC, customer;

    @BeforeEach
    void resetData() {
        // DELETE, not TRUNCATE: TRUNCATE makes new data files every time, which is very slow on Windows.
        for (String table : List.of("product_audit", "product_image", "product_category", "stock_reservation",
                "product_variant", "product", "customer_order", "category_attribute", "category", "merchant", "app_user")) {
            jdbc.sql("DELETE FROM " + table).update();
        }
        jdbc.sql("""
                INSERT INTO app_user (id, phone, role) VALUES
                  (1, '9000000001', 'ADMIN'), (2, '9000000002', 'MERCHANT'), (3, '9000000003', 'MERCHANT'),
                  (4, '9000000004', 'MERCHANT'), (5, '9000000005', 'CUSTOMER')
                """).update();
        jdbc.sql("""
                INSERT INTO merchant (id, user_id, store_name, status) VALUES
                  (10, 2, 'Store A', 'ACTIVE'), (20, 3, 'Store B', 'ACTIVE'), (30, 4, 'Store C', 'PENDING')
                """).update();
        jdbc.sql("""
                INSERT INTO category (id, parent_id, name, slug, requires_size_chart, is_returnable, is_active) VALUES
                  (100, NULL, 'Clothing', 'clothing', false, true, true),
                  (101, 100, 'Kurtas', 'kurtas', true, true, true),
                  (200, NULL, 'Beauty', 'beauty', false, false, true),
                  (201, 200, 'Lipstick', 'lipstick', false, false, true),
                  (300, NULL, 'Old', 'old', false, true, false)
                """).update();
        jdbc.sql("""
                INSERT INTO category_attribute (category_id, code, label, is_variant_axis, is_required, allowed_values, sort_order) VALUES
                  (100, 'size',  'Size',  true,  true,  '["XS","S","M","L","XL"]', 1),
                  (100, 'color', 'Color', true,  true,  NULL, 2),
                  (101, 'fabric','Fabric',false, true,  '["Cotton","Silk","Rayon"]', 3),
                  (101, 'fit',   'Fit',   false, false, '["Regular","Slim"]', 4),
                  (200, 'shade', 'Shade', true,  true,  NULL, 1),
                  (200, 'skin_type', 'Skin type', false, false, NULL, 2)
                """).update();
        imageKit.clear();
        admin = Long.toString(ADMIN);
        merchantA = Long.toString(USER_A);
        merchantB = Long.toString(USER_B);
        merchantC = Long.toString(USER_C);
        customer = Long.toString(CUSTOMER);
    }

    // ---------- request helpers ----------

    /** Makes the request as this user, without any login. */
    protected RequestPostProcessor as(String userId) {
        CurrentUser user = users.findCurrentUser(Long.valueOf(userId)).orElseThrow();
        return authentication(UsernamePasswordAuthenticationToken.authenticated(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))));
    }

    protected ResultActions call(MockHttpServletRequestBuilder req, String userId, Object body) throws Exception {
        if (userId != null) {
            req.with(as(userId));
        }
        if (body != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(body instanceof String s ? s : json.writeValueAsString(body));
        }
        return mvc.perform(req);
    }

    protected ResultActions doGet(String url, String userId) throws Exception {
        return call(get(url), userId, null);
    }

    protected ResultActions doPost(String url, String userId, Object body) throws Exception {
        return call(post(url), userId, body);
    }

    protected ResultActions doPut(String url, String userId, Object body) throws Exception {
        return call(put(url), userId, body);
    }

    protected ResultActions doDelete(String url, String userId) throws Exception {
        return call(delete(url), userId, null);
    }

    protected static <T> T read(ResultActions result, String path) throws Exception {
        MvcResult r = result.andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    // ---------- test data ----------

    protected static Map<String, Object> kurta() {
        Map<String, Object> m = new HashMap<>();
        m.put("categoryId", KURTAS);
        m.put("title", "Red Cotton Kurta");
        m.put("brand", "Udgir Weaves");
        m.put("hsnCode", "6211");
        m.put("attributes", Map.of("fabric", "Cotton"));
        m.put("sizeChart", List.of(Map.of("size", "M", "chest_in", 40), Map.of("size", "L", "chest_in", 42)));
        m.put("manufacturerInfo", "Made by Store A, Udgir 413517");
        return m;
    }

    protected static Map<String, Object> lipstick() {
        Map<String, Object> m = new HashMap<>();
        m.put("categoryId", LIPSTICK);
        m.put("title", "Ruby Matte Lipstick");
        m.put("hsnCode", "3304");
        m.put("manufacturerInfo", "Packed by Store A, Udgir");
        return m;
    }

    protected static Map<String, Object> variant(String sku, String color, String size, int stock) {
        Map<String, Object> m = new HashMap<>();
        m.put("sku", sku);
        m.put("options", Map.of("color", color, "size", size));
        m.put("mrp", 999);
        m.put("sellingPrice", 799);
        m.put("stockQty", stock);
        m.put("weightGrams", 300);
        return m;
    }

    protected long createProduct(String userId, Map<String, Object> body) throws Exception {
        return ((Number) read(doPost("/api/merchants/me/products", userId, body), "$.data.id")).longValue();
    }

    protected void addVariants(String userId, long productId, List<Map<String, Object>> variants) throws Exception {
        doPost("/api/merchants/me/products/" + productId + "/variants", userId, Map.of("variants", variants))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated());
    }

    protected void addImage(String userId, long merchantId, long productId, String fileId) throws Exception {
        imageKit.upload(fileId, "/products/" + merchantId + "/" + fileId + ".jpg", 200_000, "image/jpeg");
        doPost("/api/merchants/me/products/" + productId + "/images", userId, Map.of("fileId", fileId))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated());
    }

    /** A published Kurta of Merchant A with Red/M (stock 10) and Red/L (stock 5). */
    protected long publishedKurta() throws Exception {
        long id = createProduct(merchantA, kurta());
        addVariants(merchantA, id, List.of(variant("KRT-RED-M", "Red", "M", 10), variant("KRT-RED-L", "Red", "L", 5)));
        addImage(merchantA, MERCHANT_A, id, "img-" + id);
        doPost("/api/merchants/me/products/" + id + "/status", merchantA, Map.of("status", "ACTIVE"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        return id;
    }

    protected long variantId(String sku) {
        return jdbc.sql("SELECT id FROM product_variant WHERE sku = :s").param("s", sku).query(Long.class).single();
    }

    protected long createOrder() {
        return jdbc.sql("""
                INSERT INTO customer_order (order_no, customer_id, idempotency_key, address_snapshot, payment_method,
                    order_items, items_total, taxable_total, tax_total, grand_total)
                VALUES ('UF-' || substr(md5(random()::text), 1, 16), 5, gen_random_uuid()::text, '{}', 'PREPAID', '[{"line_no":1}]', 100, 100, 0, 100)
                RETURNING id
                """).query(Long.class).single();
    }
}
