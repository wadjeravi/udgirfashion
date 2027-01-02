package com.texity.udgirfashion.catalog;

import com.texity.udgirfashion.support.IntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Test cases PO-01 to PO-54 from "UdgirFashion Product and Inventory Test Cases.pdf". */
class ProductOnboardingIT extends IntegrationTest {

    private static final String PRODUCTS = "/api/merchants/me/products";

    private static String product(long id) {
        return PRODUCTS + "/" + id;
    }

    @Nested
    @DisplayName("1. Create product")
    class Create {

        @Test
        @DisplayName("PO-01 valid product is created as DRAFT and hidden")
        void po01() throws Exception {
            var res = doPost(PRODUCTS, merchantA, kurta()).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.data.status").value("DRAFT"))
                    .andExpect(jsonPath("$.data.merchantId").value(MERCHANT_A))
                    .andExpect(jsonPath("$.data.slug").value("red-cotton-kurta"));
            long id = ((Number) read(res, "$.data.id")).longValue();
            doGet("/api/products/" + id, null).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("PO-02 merchant that isn't approved gets 403 MERCHANT_NOT_ACTIVE")
        void po02() throws Exception {
            doPost(PRODUCTS, merchantC, kurta()).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("MERCHANT_NOT_ACTIVE"));
        }

        @Test
        @DisplayName("PO-03 customer gets 403 FORBIDDEN")
        void po03() throws Exception {
            doPost(PRODUCTS, customer, kurta()).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        }

        @Test
        @DisplayName("PO-04 not logged in gets 401 UNAUTHORIZED")
        void po04() throws Exception {
            doPost(PRODUCTS, null, kurta()).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        }

        @Test
        @DisplayName("PO-05 missing title, category or HSN names each field")
        void po05() throws Exception {
            Map<String, Object> body = kurta();
            body.remove("title");
            body.remove("categoryId");
            body.remove("hsnCode");
            doPost(PRODUCTS, merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.error.details[*].field", containsInAnyOrder("title", "categoryId", "hsnCode")));
        }

        @Test
        @DisplayName("PO-06 title of 200 characters is accepted, 201 is rejected")
        void po06() throws Exception {
            Map<String, Object> body = kurta();
            body.put("title", "K".repeat(200));
            doPost(PRODUCTS, merchantA, body).andExpect(status().isCreated());
            body.put("title", "K".repeat(201));
            doPost(PRODUCTS, merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("title"));
        }

        @Test
        @DisplayName("PO-07 unknown or inactive category gives a clear 400")
        void po07() throws Exception {
            Map<String, Object> body = kurta();
            body.put("categoryId", 999999);
            doPost(PRODUCTS, merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("CATEGORY_NOT_FOUND"));
            body.put("categoryId", OLD_CATEGORY);
            doPost(PRODUCTS, merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("CATEGORY_NOT_FOUND"));
        }

        @Test
        @DisplayName("PO-08 merchantId in the body is ignored")
        void po08() throws Exception {
            Map<String, Object> body = kurta();
            body.put("merchantId", MERCHANT_B);
            doPost(PRODUCTS, merchantA, body).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.merchantId").value(MERCHANT_A));
        }

        @Test
        @DisplayName("PO-09 same title twice in one store gets different slugs")
        void po09() throws Exception {
            doPost(PRODUCTS, merchantA, kurta()).andExpect(jsonPath("$.data.slug").value("red-cotton-kurta"));
            doPost(PRODUCTS, merchantA, kurta()).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.slug").value("red-cotton-kurta-2"));
        }

        @Test
        @DisplayName("PO-10 two stores can use the same title")
        void po10() throws Exception {
            doPost(PRODUCTS, merchantA, kurta()).andExpect(status().isCreated());
            doPost(PRODUCTS, merchantB, kurta()).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.slug").value("red-cotton-kurta"));
        }

        @Test
        @DisplayName("PO-11 required category attribute missing")
        void po11() throws Exception {
            Map<String, Object> body = kurta();
            body.put("attributes", Map.of());
            doPost(PRODUCTS, merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("attributes.fabric"))
                    .andExpect(jsonPath("$.error.details[0].code").value("ATTRIBUTE_REQUIRED"));
        }

        @Test
        @DisplayName("PO-12 attribute value not in the allowed list; allowed values match any case")
        void po12() throws Exception {
            Map<String, Object> body = kurta();
            body.put("attributes", Map.of("fabric", "Polyester"));
            doPost(PRODUCTS, merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("VALUE_NOT_ALLOWED"));
            body.put("attributes", Map.of("fabric", "cotton"));
            doPost(PRODUCTS, merchantA, body).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.attributes.fabric").value("Cotton"));
        }

        @Test
        @DisplayName("PO-13 and PO-14 extra categories are saved once, main category not repeated")
        void po13po14() throws Exception {
            Map<String, Object> body = kurta();
            body.put("extraCategoryIds", List.of(BEAUTY, BEAUTY, KURTAS));
            doPost(PRODUCTS, merchantA, body).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.extraCategoryIds", hasSize(1)))
                    .andExpect(jsonPath("$.data.extraCategoryIds[0]").value(BEAUTY));
            body.put("extraCategoryIds", List.of(424242));
            doPost(PRODUCTS, merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("CATEGORY_NOT_FOUND"));
        }

        @Test
        @DisplayName("PO-15 script and Marathi text are stored exactly as sent")
        void po15() throws Exception {
            Map<String, Object> body = kurta();
            body.put("title", "<script>alert(1)</script> लाल कुर्ता");
            body.put("description", "सुती कापड");
            doPost(PRODUCTS, merchantA, body).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.title").value("<script>alert(1)</script> लाल कुर्ता"))
                    .andExpect(jsonPath("$.data.description").value("सुती कापड"))
                    .andExpect(jsonPath("$.data.slug").value("script-alert-1-script"));
            Map<String, Object> marathiOnly = kurta();
            marathiOnly.put("title", "लाल कुर्ता");
            doPost(PRODUCTS, merchantA, marathiOnly).andExpect(jsonPath("$.data.slug").value("product"));
        }
    }

    @Nested
    @DisplayName("2. Variants")
    class Variants {

        private String variants(long id) {
            return product(id) + "/variants";
        }

        @Test
        @DisplayName("PO-16 three variants added together")
        void po16() throws Exception {
            long id = createProduct(merchantA, kurta());
            doPost(variants(id), merchantA, Map.of("variants", List.of(variant("R-S", "Red", "S", 5),
                    variant("R-M", "Red", "M", 5), variant("B-S", "Blue", "S", 5))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.variants", hasSize(3)))
                    .andExpect(jsonPath("$.data.listPrice").value(799.0))
                    .andExpect(jsonPath("$.data.inStock").value(true));
        }

        @Test
        @DisplayName("PO-17 merchant reuses its own SKU (any case) gets 409 DUPLICATE_SKU")
        void po17() throws Exception {
            long id = createProduct(merchantA, kurta());
            addVariants(merchantA, id, List.of(variant("KRT-1", "Red", "S", 5)));
            doPost(variants(id), merchantA, Map.of("variants", List.of(variant("krt-1", "Red", "M", 5))))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("DUPLICATE_SKU"));
            doPost(variants(id), merchantA, Map.of("variants", List.of(variant("X-1", "Red", "M", 5), variant("X-1", "Red", "L", 5))))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("DUPLICATE_SKU"));
        }

        @Test
        @DisplayName("PO-18 another store can use the same SKU")
        void po18() throws Exception {
            long a = createProduct(merchantA, kurta());
            long b = createProduct(merchantB, kurta());
            addVariants(merchantA, a, List.of(variant("KRT-1", "Red", "S", 5)));
            addVariants(merchantB, b, List.of(variant("KRT-1", "Red", "S", 5)));
        }

        @Test
        @DisplayName("PO-19 and PO-20 same options twice (any case) gives 409 DUPLICATE_VARIANT")
        void po19po20() throws Exception {
            long id = createProduct(merchantA, kurta());
            addVariants(merchantA, id, List.of(variant("A1", "Red", "M", 5)));
            doPost(variants(id), merchantA, Map.of("variants", List.of(variant("A2", "Red", "M", 5))))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("DUPLICATE_VARIANT"));
            doPost(variants(id), merchantA, Map.of("variants", List.of(variant("A3", "red", "m", 5))))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("DUPLICATE_VARIANT"));
        }

        @Test
        @DisplayName("PO-21 and PO-22 selling price above MRP is rejected, equal to MRP is fine")
        void po21po22() throws Exception {
            long id = createProduct(merchantA, kurta());
            Map<String, Object> v = variant("P1", "Red", "M", 5);
            v.put("sellingPrice", 1000);
            doPost(variants(id), merchantA, Map.of("variants", List.of(v))).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("PRICE_ABOVE_MRP"));
            v.put("sellingPrice", 999);
            doPost(variants(id), merchantA, Map.of("variants", List.of(v))).andExpect(status().isCreated());
            long vid = variantId("P1");
            doPut(variants(id) + "/" + vid, merchantA, Map.of("version", 0, "sellingPrice", 1200))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("PRICE_ABOVE_MRP"));
        }

        @Test
        @DisplayName("PO-23, PO-24, PO-25 zero price, missing weight and negative stock are all named")
        void po23to25() throws Exception {
            long id = createProduct(merchantA, kurta());
            Map<String, Object> v = variant("Z1", "Red", "M", -1);
            v.put("sellingPrice", 0);
            v.remove("weightGrams");
            doPost(variants(id), merchantA, Map.of("variants", List.of(v))).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[*].field", containsInAnyOrder(
                            "variants[0].sellingPrice", "variants[0].weightGrams", "variants[0].stockQty")));
        }

        @Test
        @DisplayName("PO-26 size not allowed for the category")
        void po26() throws Exception {
            long id = createProduct(merchantA, kurta());
            doPost(variants(id), merchantA, Map.of("variants", List.of(variant("Q1", "Red", "XXXXL", 5))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("variants[0].options.size"))
                    .andExpect(jsonPath("$.error.details[0].code").value("VALUE_NOT_ALLOWED"));
        }

        @Test
        @DisplayName("PO-27 one bad variant in three: none are saved")
        void po27() throws Exception {
            long id = createProduct(merchantA, kurta());
            doPost(variants(id), merchantA, Map.of("variants", List.of(variant("G1", "Red", "S", 5),
                    variant("G2", "Red", "HUGE", 5), variant("G3", "Red", "L", 5))))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value("variants[1].options.size"));
            assertThat(jdbc.sql("SELECT count(*) FROM product_variant").query(Long.class).single()).isZero();
        }

        @Test
        @DisplayName("Missing or unknown options are named")
        void optionsMustMatchAxes() throws Exception {
            long id = createProduct(merchantA, kurta());
            Map<String, Object> v = variant("O1", "Red", "M", 5);
            v.put("options", Map.of("size", "M", "sleeve", "Full"));
            doPost(variants(id), merchantA, Map.of("variants", List.of(v))).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[*].code", containsInAnyOrder("UNKNOWN_OPTION", "OPTION_REQUIRED")));
        }
    }

    @Nested
    @DisplayName("3. Images")
    class Images {

        private String images(long id) {
            return product(id) + "/images";
        }

        @Test
        @DisplayName("PO-28 JPEG, PNG and WebP are saved; first becomes the main image")
        void po28() throws Exception {
            long id = createProduct(merchantA, kurta());
            imageKit.upload("f1", "/products/10/a.jpg", 1000, "image/jpeg");
            imageKit.upload("f2", "/products/10/b.png", 1000, "image/png");
            imageKit.upload("f3", "/products/10/c.webp", 1000, "image/webp");
            for (String f : List.of("f1", "f2", "f3")) {
                doPost(images(id), merchantA, Map.of("fileId", f)).andExpect(status().isCreated());
            }
            doGet(product(id), merchantA).andExpect(jsonPath("$.data.images", hasSize(3)))
                    .andExpect(jsonPath("$.data.primaryImageUrl").value("https://ik.imagekit.io/test/products/10/a.jpg"));
        }

        @Test
        @DisplayName("PO-29 PDF or a renamed .exe is rejected, at presign and at add")
        void po29() throws Exception {
            doPost("/api/uploads/presign", merchantA, Map.of("purpose", "PRODUCT_IMAGE", "contentType", "application/pdf", "sizeBytes", 1000))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("FILE_TYPE_NOT_ALLOWED"));
            long id = createProduct(merchantA, kurta());
            imageKit.upload("exe", "/products/10/virus.jpg", 1000, "application/x-msdownload");
            doPost(images(id), merchantA, Map.of("fileId", "exe")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("FILE_TYPE_NOT_ALLOWED"));
        }

        @Test
        @DisplayName("PO-30 exactly 5 MB is accepted, one byte more is rejected")
        void po30() throws Exception {
            long fiveMb = 5L * 1024 * 1024;
            doPost("/api/uploads/presign", merchantA, Map.of("purpose", "PRODUCT_IMAGE", "contentType", "image/jpeg", "sizeBytes", fiveMb))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.folder").value("/products/10"))
                    .andExpect(jsonPath("$.data.signature").isNotEmpty());
            doPost("/api/uploads/presign", merchantA, Map.of("purpose", "PRODUCT_IMAGE", "contentType", "image/jpeg", "sizeBytes", fiveMb + 1))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("FILE_TOO_LARGE"));
            long id = createProduct(merchantA, kurta());
            imageKit.upload("ok", "/products/10/ok.jpg", fiveMb, "image/jpeg");
            imageKit.upload("big", "/products/10/big.jpg", fiveMb + 1, "image/jpeg");
            doPost(images(id), merchantA, Map.of("fileId", "ok")).andExpect(status().isCreated());
            doPost(images(id), merchantA, Map.of("fileId", "big")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("FILE_TOO_LARGE"));
        }

        @Test
        @DisplayName("PO-31 the 11th image is rejected")
        void po31() throws Exception {
            long id = createProduct(merchantA, kurta());
            for (int i = 1; i <= 10; i++) {
                addImage(merchantA, MERCHANT_A, id, "img" + i);
            }
            imageKit.upload("img11", "/products/10/img11.jpg", 1000, "image/jpeg");
            doPost(images(id), merchantA, Map.of("fileId", "img11")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("IMAGE_LIMIT"));
        }

        @Test
        @DisplayName("PO-32 image linked to red variants keeps its filter")
        void po32() throws Exception {
            long id = createProduct(merchantA, kurta());
            imageKit.upload("red", "/products/10/red.jpg", 1000, "image/jpeg");
            doPost(images(id), merchantA, Map.of("fileId", "red", "optionFilter", Map.of("color", "Red")))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.data.images[0].optionFilter.color").value("Red"));
            imageKit.upload("bad", "/products/10/bad.jpg", 1000, "image/jpeg");
            doPost(images(id), merchantA, Map.of("fileId", "bad", "optionFilter", Map.of("sleeve", "Full")))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("UNKNOWN_OPTION"));
        }

        @Test
        @DisplayName("PO-33 and PO-34 reorder changes the main image; deleting it picks the next")
        void po33po34() throws Exception {
            long id = createProduct(merchantA, kurta());
            addImage(merchantA, MERCHANT_A, id, "one");
            addImage(merchantA, MERCHANT_A, id, "two");
            List<Integer> ids = read(doGet(product(id), merchantA), "$.data.images[*].id");
            doPut(images(id) + "/order", merchantA, Map.of("imageIds", List.of(ids.get(1), ids.get(0))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.primaryImageUrl").value("https://ik.imagekit.io/test/products/10/two.jpg"));
            doPut(images(id) + "/order", merchantA, Map.of("imageIds", List.of(ids.get(1))))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.details[0].code").value("IMAGE_LIST_MISMATCH"));
            doDelete(images(id) + "/" + ids.get(1), merchantA).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.primaryImageUrl").value("https://ik.imagekit.io/test/products/10/one.jpg"));
            assertThat(imageKit.deleted).containsExactly("two");
        }

        @Test
        @DisplayName("PO-35 a file uploaded into another store's folder is rejected")
        void po35() throws Exception {
            long id = createProduct(merchantA, kurta());
            imageKit.upload("bfile", "/products/20/b.jpg", 1000, "image/jpeg");
            doPost(images(id), merchantA, Map.of("fileId", "bfile")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("FILE_NOT_OWNED"));
            doPost(images(id), merchantA, Map.of("fileId", "never-uploaded")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("FILE_NOT_FOUND"));
        }

        @Test
        @DisplayName("The same file can't be attached twice")
        void sameFileTwice() throws Exception {
            long id = createProduct(merchantA, kurta());
            addImage(merchantA, MERCHANT_A, id, "dup");
            doPost(images(id), merchantA, Map.of("fileId", "dup")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("IMAGE_ALREADY_USED"));
        }
    }

    @Nested
    @DisplayName("4. Publish")
    class Publish {

        private String statusUrl(long id) {
            return product(id) + "/status";
        }

        @Test
        @DisplayName("PO-36 complete product is published and visible")
        void po36() throws Exception {
            long id = publishedKurta();
            doGet("/api/products/" + id, null).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.title").value("Red Cotton Kurta"))
                    .andExpect(jsonPath("$.data.variants", hasSize(2)))
                    .andExpect(jsonPath("$.data.seller.storeName").value("Store A"));
        }

        @Test
        @DisplayName("PO-37, PO-38, PO-39, PO-43 every missing item is listed in one 422")
        void po37po38po39po43() throws Exception {
            Map<String, Object> body = kurta();
            body.remove("sizeChart");
            long id = createProduct(merchantA, body);
            doPost(statusUrl(id), merchantA, Map.of("status", "ACTIVE")).andExpect(status().is(422))
                    .andExpect(jsonPath("$.error.code").value("PUBLISH_CHECKS_FAILED"))
                    .andExpect(jsonPath("$.error.details[*].code", containsInAnyOrder("SIZE_CHART_REQUIRED", "NO_ACTIVE_VARIANT", "NO_IMAGE")));
        }

        @Test
        @DisplayName("PO-37 a product whose only variant is inactive can't be published")
        void po37inactiveVariant() throws Exception {
            long id = createProduct(merchantA, kurta());
            addVariants(merchantA, id, List.of(variant("IV1", "Red", "M", 5)));
            addImage(merchantA, MERCHANT_A, id, "iv");
            doPut(product(id) + "/variants/" + variantId("IV1"), merchantA, Map.of("version", 0, "active", false)).andExpect(status().isOk());
            doPost(statusUrl(id), merchantA, Map.of("status", "ACTIVE")).andExpect(status().is(422))
                    .andExpect(jsonPath("$.error.details[*].code", containsInAnyOrder("NO_ACTIVE_VARIANT")));
        }

        @Test
        @DisplayName("PO-40 and PO-41 lipstick needs no size chart but needs net quantity")
        void po40po41() throws Exception {
            long id = createProduct(merchantA, lipstick());
            Map<String, Object> v = new HashMap<>(Map.of("sku", "LIP-RUBY", "options", Map.of("shade", "Ruby 02"),
                    "mrp", 499, "sellingPrice", 449, "stockQty", 20, "weightGrams", 50));
            addVariants(merchantA, id, List.of(v));
            addImage(merchantA, MERCHANT_A, id, "lip");
            doPost(statusUrl(id), merchantA, Map.of("status", "ACTIVE")).andExpect(status().is(422))
                    .andExpect(jsonPath("$.error.details[*].code", containsInAnyOrder("NET_QUANTITY_REQUIRED")));
            doPut(product(id) + "/variants/" + variantId("LIP-RUBY"), merchantA, Map.of("version", 0, "netQuantity", "4.5 g"))
                    .andExpect(status().isOk());
            doPost(statusUrl(id), merchantA, Map.of("status", "ACTIVE")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        }

        @Test
        @DisplayName("PO-42 manufacturer details missing")
        void po42() throws Exception {
            Map<String, Object> body = kurta();
            body.remove("manufacturerInfo");
            long id = createProduct(merchantA, body);
            addVariants(merchantA, id, List.of(variant("MF1", "Red", "M", 5)));
            addImage(merchantA, MERCHANT_A, id, "mf");
            doPost(statusUrl(id), merchantA, Map.of("status", "ACTIVE")).andExpect(status().is(422))
                    .andExpect(jsonPath("$.error.details[*].code", containsInAnyOrder("MANUFACTURER_INFO_REQUIRED")));
        }

        @Test
        @DisplayName("PO-44 ACTIVE to INACTIVE hides the product; DRAFT to INACTIVE is not allowed")
        void po44() throws Exception {
            long id = publishedKurta();
            doPost(statusUrl(id), merchantA, Map.of("status", "INACTIVE")).andExpect(status().isOk());
            doGet("/api/products/" + id, null).andExpect(status().isNotFound());
            long draft = createProduct(merchantA, kurta());
            doPost(statusUrl(draft), merchantA, Map.of("status", "INACTIVE")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
            doPost(statusUrl(id), merchantA, Map.of("status", "DRAFT")).andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("A published product can't lose its last image or its size chart")
        void publishedStaysComplete() throws Exception {
            long id = publishedKurta();
            int imageId = read(doGet(product(id), merchantA), "$.data.images[0].id");
            doDelete(product(id) + "/images/" + imageId, merchantA).andExpect(status().is(422));
            Map<String, Object> body = kurta();
            body.remove("sizeChart");
            body.put("version", ((Number) read(doGet(product(id), merchantA), "$.data.version")).longValue());
            doPut(product(id), merchantA, body).andExpect(status().is(422))
                    .andExpect(jsonPath("$.error.details[0].code").value("SIZE_CHART_REQUIRED"));
        }
    }

    @Nested
    @DisplayName("5. Edit, visibility and admin")
    class EditAndAdmin {

        @Test
        @DisplayName("PO-45 another store's product is 404 for read, edit and variants")
        void po45() throws Exception {
            long id = createProduct(merchantA, kurta());
            doGet(product(id), merchantB).andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("NOT_FOUND"));
            Map<String, Object> body = kurta();
            body.put("version", 0);
            doPut(product(id), merchantB, body).andExpect(status().isNotFound());
            doPost(product(id) + "/variants", merchantB, Map.of("variants", List.of(variant("X", "Red", "M", 1)))).andExpect(status().isNotFound());
            doGet(PRODUCTS, merchantB).andExpect(jsonPath("$.data", hasSize(0)));
        }

        @Test
        @DisplayName("PO-48 cheapest active variant sets list price and MRP")
        void po48() throws Exception {
            long id = publishedKurta();
            long vid = variantId("KRT-RED-L");
            doPut(product(id) + "/variants/" + vid, merchantA, Map.of("version", 0, "sellingPrice", 599)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.listPrice").value(599.0)).andExpect(jsonPath("$.data.listMrp").value(999.0));
            doGet("/api/products?sort=PRICE_ASC", null).andExpect(jsonPath("$.data[0].price").value(599.0));
        }

        @Test
        @DisplayName("PO-49 saving with an old version gets 409 CONCURRENT_UPDATE")
        void po49() throws Exception {
            long id = createProduct(merchantA, kurta());
            Map<String, Object> body = kurta();
            body.put("version", 0);
            body.put("title", "First edit");
            doPut(product(id), merchantA, body).andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(1));
            body.put("title", "Second edit from a stale screen");
            doPut(product(id), merchantA, body).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error.code").value("CONCURRENT_UPDATE"));
            body.remove("version");
            doPut(product(id), merchantA, body).andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("PO-50 and PO-51 blocked product stays hidden even when the merchant re-activates it")
        void po50po51() throws Exception {
            long id = publishedKurta();
            doPost("/api/admin/products/" + id + "/block", admin, Map.of("reason", "Fake brand")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.blocked").value(true)).andExpect(jsonPath("$.data.status").value("ACTIVE"));
            doGet("/api/products/" + id, null).andExpect(status().isNotFound());
            doPost(product(id) + "/status", merchantA, Map.of("status", "INACTIVE")).andExpect(status().isOk());
            doPost(product(id) + "/status", merchantA, Map.of("status", "ACTIVE")).andExpect(status().isOk());
            doGet("/api/products/" + id, null).andExpect(status().isNotFound());
            doPost("/api/admin/products/" + id + "/unblock", admin, null).andExpect(status().isOk());
            doGet("/api/products/" + id, null).andExpect(status().isOk());
            doPost("/api/admin/products/" + id + "/block", merchantA, Map.of("reason", "x")).andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("PO-52 suspending the merchant hides products; reinstating brings them back unchanged")
        void po52() throws Exception {
            long id = publishedKurta();
            jdbc.sql("UPDATE merchant SET status = 'SUSPENDED' WHERE id = 10").update();
            doGet("/api/products/" + id, null).andExpect(status().isNotFound());
            doGet("/api/products", null).andExpect(jsonPath("$.data", hasSize(0)));
            jdbc.sql("UPDATE merchant SET status = 'ACTIVE' WHERE id = 10").update();
            doGet("/api/products/" + id, null).andExpect(status().isOk()).andExpect(jsonPath("$.data.variants", hasSize(2)));
        }

        @Test
        @DisplayName("PO-53 deactivated category hides its products")
        void po53() throws Exception {
            long id = publishedKurta();
            jdbc.sql("UPDATE category SET is_active = false WHERE id = 101").update();
            doGet("/api/products/" + id, null).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("PO-54 admin edit is written to product_audit with old and new values")
        void po54() throws Exception {
            long id = createProduct(merchantA, kurta());
            Map<String, Object> body = kurta();
            body.put("version", 0);
            body.put("title", "Edited by admin");
            doPut("/api/admin/products/" + id, admin, body).andExpect(status().isOk());
            Map<String, Object> row = jdbc.sql("""
                    SELECT changed_by, actor_role, old_values->>'title' AS old_title, new_values->>'title' AS new_title
                    FROM product_audit WHERE product_id = :id AND change_type = 'UPDATE'
                    """).param("id", id).query().singleRow();
            assertThat(row).containsEntry("changed_by", ADMIN).containsEntry("actor_role", "ADMIN")
                    .containsEntry("old_title", "Red Cotton Kurta").containsEntry("new_title", "Edited by admin");
            doGet("/api/admin/products?merchantId=10", admin).andExpect(jsonPath("$.meta.total").value(1));
            doGet("/api/admin/products", merchantA).andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Category can't change once variants exist")
        void categoryLocked() throws Exception {
            long id = createProduct(merchantA, kurta());
            addVariants(merchantA, id, List.of(variant("CL1", "Red", "M", 5)));
            Map<String, Object> body = lipstick();
            body.put("version", 0);
            doPut(product(id), merchantA, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].code").value("CATEGORY_LOCKED"));
        }
    }

    @Nested
    @DisplayName("Customer feed")
    class Feed {

        @Test
        @DisplayName("Search matches word forms and any word order, and treats % and _ as plain text")
        void search() throws Exception {
            publishedKurta();
            for (String q : List.of("kurtas", "kurta red", "otto", "udgir weaves")) {
                mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products").param("q", q))
                        .andExpect(jsonPath("$.meta.total").value(1));
            }
            for (String q : List.of("%", "_", "!", "saree")) {
                mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products").param("q", q))
                        .andExpect(jsonPath("$.meta.total").value(0));
            }
        }

        @Test
        @DisplayName("Every sort works, filters combine, and paging keeps the total")
        void sortsFiltersAndPages() throws Exception {
            publishedKurta();
            for (String sort : List.of("NEWEST", "PRICE_ASC", "PRICE_DESC", "POPULAR", "RATING")) {
                doGet("/api/products?sort=" + sort, null).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(1)));
            }
            doGet("/api/products?brand=UDGIR weaves&minPrice=700&maxPrice=800&inStock=true&categoryId=" + KURTAS, null)
                    .andExpect(jsonPath("$.meta.total").value(1));
            doGet("/api/products?brand=Other", null).andExpect(jsonPath("$.meta.total").value(0));
            doGet("/api/products?page=3&size=1", null).andExpect(jsonPath("$.data", hasSize(0)))
                    .andExpect(jsonPath("$.meta.total").value(1));
            doGet("/api/products?page=2147483647", null).andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("The merchant list filters by status and text, with variant count and total stock")
        void merchantList() throws Exception {
            publishedKurta();
            createProduct(merchantA, lipstick());
            doGet("/api/merchants/me/products", merchantA).andExpect(jsonPath("$.meta.total").value(2));
            doGet("/api/merchants/me/products?status=active&q=kurta", merchantA).andExpect(jsonPath("$.meta.total").value(1))
                    .andExpect(jsonPath("$.data[0].variantCount").value(2)).andExpect(jsonPath("$.data[0].totalStock").value(15));
            doGet("/api/merchants/me/products?status=DRAFT", merchantA).andExpect(jsonPath("$.data[0].totalStock").value(0));
            doGet("/api/merchants/me/products", merchantB).andExpect(jsonPath("$.meta.total").value(0));
        }

        @Test
        @DisplayName("Extra categories can be added, kept and removed")
        void extraCategories() throws Exception {
            long id = createProduct(merchantA, kurta());
            for (List<Long> wanted : List.of(List.of(BEAUTY, LIPSTICK), List.of(LIPSTICK), List.<Long>of())) {
                Map<String, Object> body = kurta();
                body.put("version", ((Number) read(doGet(product(id), merchantA), "$.data.version")).longValue());
                body.put("extraCategoryIds", wanted);
                doPut(product(id), merchantA, body).andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.extraCategoryIds", hasSize(wanted.size())));
            }
        }

        @Test
        @DisplayName("Parent category, extra category, search and price filters find the product")
        void feedFilters() throws Exception {
            long id = publishedKurta();
            doGet("/api/products?categoryId=" + CLOTHING, null).andExpect(jsonPath("$.data[*].id", hasItem((int) id)));
            doGet("/api/products?categoryId=" + BEAUTY, null).andExpect(jsonPath("$.data", hasSize(0)));
            doGet("/api/products?q=kurta", null).andExpect(jsonPath("$.meta.total").value(1))
                    .andExpect(jsonPath("$.data[0].imageUrl", startsWith("https://ik.imagekit.io/test/products/10/")));
            doGet("/api/products?maxPrice=500", null).andExpect(jsonPath("$.data", hasSize(0)));
            doGet("/api/products?sort=CHEAPEST", null).andExpect(status().isBadRequest());
            Map<String, Object> body = kurta();
            body.put("version", ((Number) read(doGet(product(id), merchantA), "$.data.version")).longValue());
            body.put("extraCategoryIds", new ArrayList<>(List.of(BEAUTY)));
            doPut(product(id), merchantA, body).andExpect(status().isOk());
            doGet("/api/products?categoryId=" + BEAUTY, null).andExpect(jsonPath("$.data[*].id", hasItem((int) id)));
        }
    }
}
