package com.texity.udgirfashion.config;

import com.texity.udgirfashion.common.api.ApiError;
import com.texity.udgirfashion.common.api.ApiResponse;
import com.texity.udgirfashion.common.exception.ErrorCode;
import com.texity.udgirfashion.common.security.LocalUserFilter;
import com.texity.udgirfashion.user.repository.AppUserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Access rules for the API. There is no login yet: in "local" every call runs as a fixed test user
 * ({@link LocalUserFilter}); in every other profile protected endpoints answer 401.
 * With the "local" profile it covers /api/** except /api/images/**, and the open chain in
 * {@link com.texity.udgirfashion.security.SecurityConfig} handles the rest. In every other profile it covers all requests.
 */
@Configuration
public class ApiSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain api(HttpSecurity http, ObjectMapper json, Environment env, AppUserRepository users) throws Exception {
        if (env.acceptsProfiles(Profiles.of("local"))) {
            var path = PathPatternRequestMatcher.withDefaults();
            http.securityMatcher(new AndRequestMatcher(
                    path.matcher("/api/**"), new NegatedRequestMatcher(path.matcher("/api/images/**"))));
            http.addFilterBefore(new LocalUserFilter(users,
                    env.getRequiredProperty("app.local-user.merchant-user-id", Long.class),
                    env.getRequiredProperty("app.local-user.admin-user-id", Long.class)), AnonymousAuthenticationFilter.class);
        }
        http
                .csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories/**").permitAll()
                        .requestMatchers("/actuator/health", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/merchants/me/**").hasRole("MERCHANT")
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> write(res, json, ErrorCode.UNAUTHORIZED))
                        .accessDeniedHandler((req, res, ex) -> write(res, json, ErrorCode.FORBIDDEN)));
        return http.build();
    }

    private static void write(HttpServletResponse res, ObjectMapper json, ErrorCode code) throws IOException {
        res.setStatus(code.status().value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(res.getOutputStream(), ApiResponse.fail(new ApiError(code.name(), code.defaultMessage(), null)));
    }
}
