package com.texity.udgirfashion.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

/** Extra details of a user with role DELIVERY. Shares its id with app_user. */
@Entity
@Table(name = "delivery_partner")
@Getter
@Setter
public class DeliveryPartner {

    public static final Set<String> VEHICLE_TYPES = Set.of("CYCLE", "BIKE", "SCOOTER", "VAN");
    public static final BigDecimal DEFAULT_PAYOUT = new BigDecimal("40.00");

    @Id
    private Long userId;

    @Column(length = 20)
    private String vehicleType;

    @Column(length = 15)
    private String vehicleNo;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 6)
    private String basePincode;

    @Column(name = "is_available", nullable = false)
    private boolean available;

    @Column(precision = 8, scale = 2, nullable = false)
    private BigDecimal payoutPerDelivery = DEFAULT_PAYOUT;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(updatable = false)
    private Long createdBy;

    private Long updatedBy;
}
