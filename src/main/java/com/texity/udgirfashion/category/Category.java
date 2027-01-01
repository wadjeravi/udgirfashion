package com.texity.udgirfashion.category;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/** The other columns (commission, returns, HSN, ...) are not mapped yet and get their database defaults. */
@Entity
@Table(name = "category")
@Getter
@Setter
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null for the main categories shown on the home page. */
    private Long parentId;

    @Column(length = 80, nullable = false)
    private String name;

    @Column(length = 80)
    private String nameMr;

    /** Fixed after creation: the app uses it to identify the category. */
    @Column(length = 100, nullable = false, unique = true, updatable = false)
    private String slug;

    /** ImageKit file path. */
    @Column(length = 500)
    private String imageKey;

    @Column(nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(updatable = false)
    private Long createdBy;

    private Long updatedBy;
}
