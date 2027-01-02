package com.texity.udgirfashion.merchant.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/** Read-only view of a merchant, enough for catalog checks. Onboarding will own the full entity. */
@Getter
@Entity
@Immutable
@Table(name = "merchant")
public class Merchant {

    @Id
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "store_name", nullable = false)
    private String storeName;

    @Column(nullable = false)
    private String status;
}
