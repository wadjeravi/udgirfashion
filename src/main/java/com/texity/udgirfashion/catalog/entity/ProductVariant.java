package com.texity.udgirfashion.catalog.entity;

import com.texity.udgirfashion.common.jpa.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.util.Map;

/**
 * stock_qty and reserved_qty are written once on insert, then only by InventoryService with atomic update queries
 * (design doc LLD §5). Saving this entity never touches them.
 */
@Getter
@Setter
@Entity
@DynamicUpdate
@Table(name = "product_variant")
public class ProductVariant extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private Long productId;

    @Column(name = "merchant_id", nullable = false, updatable = false)
    private Long merchantId;

    @Column(nullable = false, updatable = false)
    private String sku;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    private Map<String, String> options;

    @Column(nullable = false)
    private BigDecimal mrp;

    @Column(name = "selling_price", nullable = false)
    private BigDecimal sellingPrice;

    @Column(name = "stock_qty", nullable = false, updatable = false)
    private Integer stockQty;

    @Column(name = "reserved_qty", nullable = false, updatable = false)
    private Integer reservedQty;

    @Column(name = "weight_grams", nullable = false)
    private Integer weightGrams;

    @Column(name = "net_quantity")
    private String netQuantity;

    private String barcode;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Version
    @Column(nullable = false)
    private Long version;
}
