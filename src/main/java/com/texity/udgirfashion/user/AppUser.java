package com.texity.udgirfashion.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.Set;

@Entity
@Table(name = "app_user")
@Getter
@Setter
public class AppUser {

    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_MERCHANT = "MERCHANT";
    public static final String ROLE_DELIVERY = "DELIVERY";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final Set<String> ROLES = Set.of(ROLE_CUSTOMER, ROLE_MERCHANT, ROLE_DELIVERY, ROLE_ADMIN);

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_INACTIVE = "INACTIVE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 15, unique = true, nullable = false)
    private String phone;

    @Column(length = 255, unique = true)
    private String email;

    /** Null for users who only log in with an OTP. */
    private String passwordHash;

    @Column(length = 60)
    private String firstName;

    @Column(length = 60)
    private String lastName;

    @Column(length = 20, nullable = false)
    private String role;

    @Column(length = 20, nullable = false)
    private String status = STATUS_ACTIVE;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    /** Null = system / self sign-up. */
    @Column(updatable = false)
    private Long createdBy;

    private Long updatedBy;

    public boolean isActiveAdmin() {
        return ROLE_ADMIN.equals(role) && STATUS_ACTIVE.equals(status);
    }
}
