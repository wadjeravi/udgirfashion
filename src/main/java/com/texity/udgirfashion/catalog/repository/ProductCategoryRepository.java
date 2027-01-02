package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.ProductCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductCategoryRepository extends JpaRepository<ProductCategory, ProductCategory.Key> {

    List<ProductCategory> findByProductIdOrderByCategoryId(Long productId);
}
