package com.texity.udgirfashion.inventory;

import com.texity.udgirfashion.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Test cases INV-01 to INV-15: merchant stock changes, one at a time and in bulk. */
class InventoryApiIT extends IntegrationTest {

    private static final String BULK = "/api/merchants/me/inventory";

    private String variantUrl(long productId, long variantId) {
        return "/api/merchants/me/products/" + productId + "/variants/" + variantId;
    }

    private int stock(String sku) {
        return jdbc.sql("SELECT stock_qty FROM product_variant WHERE sku = :s").param("s", sku).query(Integer.class).single();
    }

    private long version(String sku) {
        return jdbc.sql("SELECT version FROM product_variant WHERE sku = :s").param("s", sku).query(Long.class).single();
    }

    private void hold(String sku, int qty) {
        jdbc.sql("UPDATE product_variant SET reserved_qty = :q WHERE sku = :s").param("q", qty).param("s", sku).update();
    }

    @Test
    @DisplayName("INV-01 stock 10 to 25 is saved with a STOCK audit row")
    void inv01() throws Exception {
        long id = publishedKurta();
        doPut(variantUrl(id, variantId("KRT-RED-M")), merchantA, Map.of("version", 0, "stockQty", 25)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.variants[0].stockQty").value(25));
        Map<String, Object> audit = jdbc.sql("""
                SELECT changed_by, old_values->>'stockQty' AS old_qty, new_values->>'stockQty' AS new_qty
                FROM product_audit WHERE change_type = 'STOCK'
                """).query().singleRow();
        assertThat(audit).containsEntry("changed_by", USER_A).containsEntry("old_qty", "10").containsEntry("new_qty", "25");
    }

    @Test
    @DisplayName("INV-02 and INV-03 stock can equal held stock but not go below it")
    void inv02inv03() throws Exception {
        long id = publishedKurta();
        hold("KRT-RED-M", 3);
        long vid = variantId("KRT-RED-M");
        doPut(variantUrl(id, vid), merchantA, Map.of("version", version("KRT-RED-M"), "stockQty", 2)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("STOCK_BELOW_RESERVED"));
        assertThat(stock("KRT-RED-M")).isEqualTo(10);
        doPut(variantUrl(id, vid), merchantA, Map.of("version", version("KRT-RED-M"), "stockQty", 3)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.variants[0].availableQty").value(0));
    }

    @Test
    @DisplayName("INV-04 and INV-05 out of stock is still shown, and comes back in stock")
    void inv04inv05() throws Exception {
        long id = publishedKurta();
        doPut(variantUrl(id, variantId("KRT-RED-M")), merchantA, Map.of("version", 0, "stockQty", 0)).andExpect(status().isOk());
        doPut(variantUrl(id, variantId("KRT-RED-L")), merchantA, Map.of("version", 0, "stockQty", 0)).andExpect(status().isOk());
        doGet("/api/products/" + id, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.inStock").value(false))
                .andExpect(jsonPath("$.data.variants[0].inStock").value(false));
        doGet("/api/products?inStock=true", null).andExpect(jsonPath("$.data", hasSize(0)));
        doPut(variantUrl(id, variantId("KRT-RED-M")), merchantA, Map.of("version", version("KRT-RED-M"), "stockQty", 5)).andExpect(status().isOk());
        doGet("/api/products/" + id, null).andExpect(jsonPath("$.data.inStock").value(true));
    }

    @Test
    @DisplayName("INV-06 another store's variant is 404")
    void inv06() throws Exception {
        long id = publishedKurta();
        doPut(variantUrl(id, variantId("KRT-RED-M")), merchantB, Map.of("version", 0, "stockQty", 99)).andExpect(status().isNotFound());
        assertThat(stock("KRT-RED-M")).isEqualTo(10);
    }

    @Test
    @DisplayName("INV-07 and INV-08 inactive variants disappear; all inactive hides the product")
    void inv07inv08() throws Exception {
        long id = publishedKurta();
        doPut(variantUrl(id, variantId("KRT-RED-M")), merchantA, Map.of("version", 0, "active", false)).andExpect(status().isOk());
        doGet("/api/products/" + id, null).andExpect(jsonPath("$.data.variants", hasSize(1)));
        doPut(variantUrl(id, variantId("KRT-RED-L")), merchantA, Map.of("version", 0, "active", false)).andExpect(status().isOk());
        doGet("/api/products/" + id, null).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Stale variant version gets 409 CONCURRENT_UPDATE")
    void staleVariantVersion() throws Exception {
        long id = publishedKurta();
        long vid = variantId("KRT-RED-M");
        doPut(variantUrl(id, vid), merchantA, Map.of("version", 0, "stockQty", 12)).andExpect(status().isOk());
        doPut(variantUrl(id, vid), merchantA, Map.of("version", 0, "stockQty", 15)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CONCURRENT_UPDATE"));
        assertThat(stock("KRT-RED-M")).isEqualTo(12);
    }

    @Test
    @DisplayName("INV-09 JSON with 500 rows is applied")
    void inv09() throws Exception {
        long id = createProduct(merchantA, lipstick());
        List<Map<String, Object>> variants = new ArrayList<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            if (i % 50 == 0 && !variants.isEmpty()) {
                addVariants(merchantA, id, variants);
                variants = new ArrayList<>();
            }
            variants.add(Map.of("sku", "S" + i, "options", Map.of("shade", "Shade " + i), "mrp", 499, "sellingPrice", 449,
                    "stockQty", 1, "weightGrams", 50));
            rows.add(Map.of("sku", "S" + i, "stockQty", 7));
        }
        addVariants(merchantA, id, variants);
        doPut(BULK, merchantA, Map.of("items", rows)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(500)).andExpect(jsonPath("$.data.failed").value(0));
        assertThat(jdbc.sql("SELECT sum(stock_qty) FROM product_variant").query(Long.class).single()).isEqualTo(3500);
    }

    @Test
    @DisplayName("INV-10 JSON with 501 rows is rejected and nothing changes")
    void inv10() throws Exception {
        publishedKurta();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < 501; i++) {
            rows.add(Map.of("sku", "KRT-RED-M", "stockQty", 99));
        }
        doPut(BULK, merchantA, Map.of("items", rows)).andExpect(status().isBadRequest());
        assertThat(stock("KRT-RED-M")).isEqualTo(10);
    }

    @Test
    @DisplayName("INV-11, INV-12, INV-13 every row gets a result; unknown, other-store and duplicate SKUs fail alone")
    void inv11to13() throws Exception {
        publishedKurta();
        long b = createProduct(merchantB, kurta());
        addVariants(merchantB, b, List.of(variant("B-ONLY", "Red", "M", 4)));
        hold("KRT-RED-L", 3);
        doPut(BULK, merchantA, Map.of("items", List.of(
                Map.of("sku", "KRT-RED-M", "stockQty", 20, "sellingPrice", 750),
                Map.of("sku", "NO-SUCH-SKU", "stockQty", 1),
                Map.of("sku", "B-ONLY", "stockQty", 100),
                Map.of("sku", "KRT-RED-L", "stockQty", 1),
                Map.of("sku", "KRT-RED-L", "stockQty", 9))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(5))
                .andExpect(jsonPath("$.data.updated").value(1))
                .andExpect(jsonPath("$.data.failed").value(4))
                .andExpect(jsonPath("$.data.rows[0].status").value("UPDATED"))
                .andExpect(jsonPath("$.data.rows[1].code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.data.rows[2].code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.data.rows[3].code").value("DUPLICATE_ROW"))
                .andExpect(jsonPath("$.data.rows[4].code").value("DUPLICATE_ROW"));
        assertThat(stock("KRT-RED-M")).isEqualTo(20);
        assertThat(stock("B-ONLY")).isEqualTo(4);
        assertThat(stock("KRT-RED-L")).isEqualTo(5);
    }

    @Test
    @DisplayName("Bulk row below held stock or price above MRP fails with a reason")
    void bulkRowRules() throws Exception {
        publishedKurta();
        hold("KRT-RED-L", 3);
        doPut(BULK, merchantA, Map.of("items", List.of(
                Map.of("sku", "KRT-RED-L", "stockQty", 2),
                Map.of("sku", "KRT-RED-M", "stockQty", 10, "sellingPrice", 5000))))
                .andExpect(jsonPath("$.data.rows[0].code").value("STOCK_BELOW_RESERVED"))
                .andExpect(jsonPath("$.data.rows[1].code").value("VALIDATION_FAILED"));
    }

    @Test
    @DisplayName("INV-11 and INV-15 CSV saved by Excel (UTF-8 with BOM) with good and bad rows")
    void inv11inv15csv() throws Exception {
        publishedKurta();
        String csv = "\uFEFFSKU,StockQty,SellingPrice\r\nKRT-RED-M,30,\r\nKRT-RED-L,abc,\r\nNOPE,3,\r\n";
        uploadCsv(csv).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updated").value(1))
                .andExpect(jsonPath("$.data.rows[0].row").value(2))
                .andExpect(jsonPath("$.data.rows[1].code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.data.rows[1].message").value("stockQty must be a whole number"))
                .andExpect(jsonPath("$.data.rows[2].code").value("NOT_FOUND"));
        assertThat(stock("KRT-RED-M")).isEqualTo(30);
    }

    @Test
    @DisplayName("INV-14 empty file, wrong columns or more than 500 rows give a clear 400")
    void inv14() throws Exception {
        publishedKurta();
        uploadCsv("").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("EMPTY_FILE"));
        uploadCsv("product,qty\nKRT-RED-M,5\n").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].code").value("MISSING_COLUMNS"));
        uploadCsv("sku,stockQty\n").andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("EMPTY_FILE"));
        StringBuilder big = new StringBuilder("sku,stockQty\n");
        for (int i = 0; i < 501; i++) {
            big.append("S").append(i).append(",1\n");
        }
        uploadCsv(big.toString()).andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("TOO_MANY_ROWS"));
    }

    @Test
    @DisplayName("Bulk update needs an active store")
    void bulkNeedsActiveStore() throws Exception {
        doPut(BULK, merchantC, Map.of("items", List.of(Map.of("sku", "X", "stockQty", 1)))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("MERCHANT_NOT_ACTIVE"));
    }

    private org.springframework.test.web.servlet.ResultActions uploadCsv(String content) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "stock.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
        return mvc.perform(multipart(BULK + "/csv").file(file).header("Authorization", "Bearer " + merchantA));
    }
}
