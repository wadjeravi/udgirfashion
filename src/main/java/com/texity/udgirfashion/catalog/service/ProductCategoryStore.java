package com.texity.udgirfashion.catalog.service;

import com.texity.udgirfashion.catalog.entity.ProductCategory;
import com.texity.udgirfashion.catalog.repository.ProductCategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** The extra categories a product is also listed under (product_category). The main one is product.category_id. */
@Service
public class ProductCategoryStore {

    private final ProductCategoryRepository links;

    public ProductCategoryStore(ProductCategoryRepository links) {
        this.links = links;
    }

    /** Removes the categories no longer wanted and adds the new ones. */
    @Transactional
    public void replace(long productId, List<Long> categoryIds) {
        List<ProductCategory> current = links.findByProductIdOrderByCategoryId(productId);
        List<Long> currentIds = current.stream().map(ProductCategory::getCategoryId).toList();
        links.deleteAll(current.stream().filter(l -> !categoryIds.contains(l.getCategoryId())).toList());
        links.saveAll(categoryIds.stream().filter(id -> !currentIds.contains(id))
                .map(id -> new ProductCategory(productId, id)).toList());
    }

    @Transactional(readOnly = true)
    public List<Long> list(long productId) {
        return links.findByProductIdOrderByCategoryId(productId).stream().map(ProductCategory::getCategoryId).toList();
    }
}
