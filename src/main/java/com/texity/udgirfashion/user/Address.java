package com.texity.udgirfashion.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "address")
@Getter
@Setter
public class Address {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(length = 60, nullable = false)
    private String contactFirstName;

    @Column(length = 60)
    private String contactLastName;

    @Column(length = 15, nullable = false)
    private String contactPhone;

    @Column(length = 255, nullable = false)
    private String addressLine1;

    @Column(length = 255)
    private String addressLine2;

    @Column(length = 120)
    private String landmark;

    @Column(length = 80, nullable = false)
    private String city;

    @Column(length = 80, nullable = false)
    private String state;

    /** GST state code, e.g. "27" for Maharashtra. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 2, nullable = false)
    private String stateCode;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 6, nullable = false)
    private String pincode;

    @Column(precision = 9, scale = 6)
    private BigDecimal lat;

    @Column(precision = 9, scale = 6)
    private BigDecimal lng;

    @Column(name = "is_default", nullable = false)
    private boolean defaultAddress;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(updatable = false)
    private Long createdBy;

    private Long updatedBy;
}
