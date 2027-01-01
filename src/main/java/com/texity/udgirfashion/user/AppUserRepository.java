package com.texity.udgirfashion.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByPhone(String phone);

    boolean existsByPhone(String phone);

    boolean existsByEmailIgnoreCase(String email);

    List<AppUser> findAllByOrderByIdDesc();

    List<AppUser> findByRoleOrderByIdDesc(String role);
}
