package com.texity.udgirfashion.user.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.Immutable;

/** Read-only view of a user, enough to know who is calling. The auth module will own the full entity. */
@Getter
@Entity
@Immutable
@Table(name = "app_user")
public class AppUser {

    @Id
    private Long id;

    @Column(nullable = false)
    private String role;
}
