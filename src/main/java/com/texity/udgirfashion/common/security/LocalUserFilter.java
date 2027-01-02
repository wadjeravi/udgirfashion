package com.texity.udgirfashion.common.security;

import com.texity.udgirfashion.user.repository.AppUserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * TEMPORARY, until login is built. Nobody logs in: admin APIs run as one fixed admin and every other API as one
 * fixed merchant (app.local-user in application-local.yaml). ApiSecurityConfig adds it only in the "local" profile.
 */
public class LocalUserFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LocalUserFilter.class);

    private final AppUserRepository users;
    private final long merchantUserId;
    private final long adminUserId;

    public LocalUserFilter(AppUserRepository users, long merchantUserId, long adminUserId) {
        this.users = users;
        this.merchantUserId = merchantUserId;
        this.adminUserId = adminUserId;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        long userId = req.getRequestURI().startsWith(req.getContextPath() + "/api/admin/") ? adminUserId : merchantUserId;
        Optional<CurrentUser> found = users.findCurrentUser(userId);
        if (found.isPresent()) {
            CurrentUser user = found.get();
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))));
            SecurityContextHolder.setContext(context);
        } else {
            log.warn("Local test user {} is not in the database. Run dev/dev-seed.sql once.", userId);
        }
        chain.doFilter(req, res);
    }
}
