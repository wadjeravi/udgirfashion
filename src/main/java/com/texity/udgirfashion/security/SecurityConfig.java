package com.texity.udgirfashion.security;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * No login tokens for now. /api/admin/** is open here, and AdminCheckInterceptor lets a request through only
 * if its adminId param belongs to an active admin in the database.
 * With the "local" profile everything else is open; with any other profile everything else is blocked,
 * apart from the public paths below.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, Environment env) throws Exception {
        boolean local = env.acceptsProfiles(Profiles.of("local"));
        http
            // Safe to disable: no cookies or sessions are used.
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> {
                auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
                auth.requestMatchers("/api/admin/**").permitAll();
                auth.requestMatchers(HttpMethod.GET, "/api/categories").permitAll();
                auth.requestMatchers(HttpMethod.POST, "/api/auth/admin/login").permitAll();
                auth.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll();
                if (local) {
                    auth.anyRequest().permitAll();
                } else {
                    auth.anyRequest().denyAll();
                }
            });
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
