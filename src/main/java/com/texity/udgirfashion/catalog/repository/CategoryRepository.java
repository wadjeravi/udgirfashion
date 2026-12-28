package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
