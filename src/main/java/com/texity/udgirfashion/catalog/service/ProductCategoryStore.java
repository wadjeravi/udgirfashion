package com.texity.udgirfashion.catalog.service;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** The extra categories a product is also listed under (product_category). The main one is product.category_id. */
@Service
public class ProductCategoryStore {

    private final JdbcClient jdbc;

    public ProductCategoryStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void replace(long productId, List<Long> categoryIds, long actorId) {
        jdbc.sql("DELETE FROM product_category WHERE product_id = :p").param("p", productId).update();
        for (Long categoryId : categoryIds) {
            jdbc.sql("""
                    INSERT INTO product_category (product_id, category_id, created_by, updated_by)
                    VALUES (:p, :c, :a, :a)
                    """).param("p", productId).param("c", categoryId).param("a", actorId).update();
        }
    }

    @Transactional(readOnly = true)
    public List<Long> list(long productId) {
        return jdbc.sql("SELECT category_id FROM product_category WHERE product_id = :p ORDER BY category_id")
                .param("p", productId).query(Long.class).list();
    }
}
