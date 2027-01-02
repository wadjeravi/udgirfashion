package com.texity.udgirfashion.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;

@Getter
@Entity
@Immutable
@Table(name = "category_attribute")
public class CategoryAttribute {

    @Id
    private Long id;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(nullable = false)
    private String code;

    @Column(nullable = false)
    private String label;

    @Column(name = "is_variant_axis", nullable = false)
    private boolean variantAxis;

    @Column(name = "is_required", nullable = false)
    private boolean required;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "allowed_values")
    private List<String> allowedValues;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
