package com.texity.udgirfashion.catalog.entity;

import com.texity.udgirfashion.common.jpa.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;

@Getter
@Setter
@Entity
@Table(name = "product_image")
public class ProductImage extends AuditedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false, updatable = false)
    private Long productId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "option_filter")
    private Map<String, String> optionFilter;

    @Column(name = "imagekit_file_id", nullable = false, updatable = false)
    private String imagekitFileId;

    @Column(name = "file_path", nullable = false, updatable = false)
    private String filePath;

    private Integer width;

    private Integer height;

    @Column(name = "size_bytes")
    private Long sizeBytes;

    @Column(name = "alt_text")
    private String altText;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
}
