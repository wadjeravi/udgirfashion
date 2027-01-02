package com.texity.udgirfashion.catalog.repository;

import com.texity.udgirfashion.catalog.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query("select c.id from Category c where c.parentId in :parentIds")
    List<Long> findChildIds(@Param("parentIds") Collection<Long> parentIds);
}
