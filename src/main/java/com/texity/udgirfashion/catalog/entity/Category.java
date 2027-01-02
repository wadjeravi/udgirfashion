package com.texity.udgirfashion.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/** Read-only here; admin category management will own writes. */
@Getter
@Entity
@Immutable
@Table(name = "category")
public class Category {

    @Id
    private Long id;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(nullable = false)
    private String name;

    @Column(name = "is_returnable", nullable = false)
    private boolean returnable;

    @Column(name = "return_window_days", nullable = false)
    private int returnWindowDays;

    @Column(name = "requires_size_chart", nullable = false)
    private boolean requiresSizeChart;

    @Column(name = "is_active", nullable = false)
    private boolean active;
}
