package com.texity.udgirfashion.catalog.entity;

import com.texity.udgirfashion.common.jpa.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/** An extra category a product is also listed under. */
@Getter
@NoArgsConstructor
@Entity
@IdClass(ProductCategory.Key.class)
@Table(name = "product_category")
public class ProductCategory extends AuditedEntity {

    public record Key(Long productId, Long categoryId) implements Serializable {
    }

    @Id
    @Column(name = "product_id")
    private Long productId;

    @Id
    @Column(name = "category_id")
    private Long categoryId;

    public ProductCategory(Long productId, Long categoryId) {
        this.productId = productId;
        this.categoryId = categoryId;
    }
}
