package com.texity.udgirfashion.catalog.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * Keeps product.list_price, list_mrp, in_stock and primary_image_key in line with variants and images.
 * Called in the same transaction as every price, stock, variant or image change (design doc LLD §5).
 */
@Service
public class ListingRefresher {

    private final JdbcClient jdbc;

    public ListingRefresher(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** in_stock = some active variant has stock that isn't held for unpaid orders. */
    @Transactional
    public void refresh(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return;
        }
        jdbc.sql("""
                UPDATE product p SET
                    list_price = (SELECT v.selling_price FROM product_variant v
                                   WHERE v.product_id = p.id AND v.is_active ORDER BY v.selling_price, v.id LIMIT 1),
                    list_mrp   = (SELECT v.mrp FROM product_variant v
                                   WHERE v.product_id = p.id AND v.is_active ORDER BY v.selling_price, v.id LIMIT 1),
                    in_stock   = EXISTS (SELECT 1 FROM product_variant v
                                   WHERE v.product_id = p.id AND v.is_active AND v.stock_qty > v.reserved_qty)
                WHERE p.id IN (:ids)
                """).param("ids", List.copyOf(productIds)).update();
    }

    @Transactional
    public void refreshForVariants(Collection<Long> variantIds) {
        if (variantIds.isEmpty()) {
            return;
        }
        List<Long> products = jdbc.sql("SELECT DISTINCT product_id FROM product_variant WHERE id IN (:ids)")
                .param("ids", List.copyOf(variantIds)).query(Long.class).list();
        refresh(products);
    }

    /** The main image is the first by sort order. */
    @Transactional
    public void refreshPrimaryImage(long productId) {
        jdbc.sql("""
                UPDATE product SET primary_image_key =
                    (SELECT i.file_path FROM product_image i WHERE i.product_id = :id ORDER BY i.sort_order, i.id LIMIT 1)
                WHERE id = :id
                """).param("id", productId).update();
    }
}
