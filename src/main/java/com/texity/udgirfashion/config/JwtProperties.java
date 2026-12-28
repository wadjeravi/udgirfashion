package com.texity.udgirfashion.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * @param secret   HMAC key for signing access tokens; at least 32 characters. Set JWT_SECRET outside local.
 * @param issuer   the "iss" claim; tokens from anyone else are refused
 * @param accessTokenTtl how long an access token is valid
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl) {

    public JwtProperties {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 characters (set JWT_SECRET)");
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "udgirfashion";
        }
        if (accessTokenTtl == null) {
            accessTokenTtl = Duration.ofMinutes(15);
        }
    }
}
