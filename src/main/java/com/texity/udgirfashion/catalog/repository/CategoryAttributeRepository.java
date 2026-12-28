package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.CategoryAttribute;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface CategoryAttributeRepository extends JpaRepository<CategoryAttribute, Long> {

    List<CategoryAttribute> findByCategoryIdIn(Collection<Long> categoryIds);
}
