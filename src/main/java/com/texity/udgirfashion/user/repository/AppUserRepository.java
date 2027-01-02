package com.texity.udgirfashion.user.repository;

import com.texity.udgirfashion.common.security.CurrentUser;
import com.texity.udgirfashion.user.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    /** The user with their role and, if they own a store, its id. */
    @Query("""
            select new com.texity.udgirfashion.common.security.CurrentUser(u.id, u.role, m.id)
            from AppUser u left join Merchant m on m.userId = u.id
            where u.id = :userId
            """)
    Optional<CurrentUser> findCurrentUser(@Param("userId") Long userId);
}
