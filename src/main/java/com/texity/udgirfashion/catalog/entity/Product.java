package com.texity.udgirfashion.catalog.entity;

import com.texity.udgirfashion.common.jpa.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Listing fields (list_price, list_mrp, in_stock, primary_image_key) are read-only here: only
 * ListingRefresher changes them with update queries, so saving a product never overwrites them.
 */
@Getter
@Setter
@Entity
@DynamicUpdate
@Table(name = "product")
public class Product extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "merchant_id", nullable = false, updatable = false)
    private Long merchantId;

    @Column(name = "category_id", nullable = false)
    private Long categoryId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, updatable = false)
    private String slug;

    private String description;

    private String brand;

    @Column(name = "hsn_code", nullable = false)
    private String hsnCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private Map<String, Object> attributes;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "size_chart")
    private List<Map<String, Object>> sizeChart;

    @Column(name = "country_of_origin", nullable = false)
    private String countryOfOrigin;

    @Column(name = "manufacturer_info")
    private String manufacturerInfo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProductStatus status;

    @Column(name = "is_blocked", nullable = false)
    private boolean blocked;

    @Column(name = "blocked_reason")
    private String blockedReason;

    @Column(name = "list_price", insertable = false, updatable = false)
    private BigDecimal listPrice;

    @Column(name = "list_mrp", insertable = false, updatable = false)
    private BigDecimal listMrp;

    @Column(name = "in_stock", insertable = false, updatable = false)
    private Boolean inStock;

    @Column(name = "primary_image_key", insertable = false, updatable = false)
    private String primaryImageKey;

    @Column(name = "rating_avg", insertable = false, updatable = false)
    private BigDecimal ratingAvg;

    @Column(name = "rating_count", insertable = false, updatable = false)
    private Integer ratingCount;

    @Column(name = "sold_count", insertable = false, updatable = false)
    private Integer soldCount;

    /** Filled in by PostgreSQL from title and brand; used only in search queries. */
    @Column(name = "search_vector", insertable = false, updatable = false, columnDefinition = "tsvector")
    private String searchVector;

    @Version
    @Column(nullable = false)
    private Long version;
}
