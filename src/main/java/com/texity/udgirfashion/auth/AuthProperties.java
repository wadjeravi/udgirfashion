package com.texity.udgirfashion.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Login settings, bound from the "auth" section of the YAML config.
 *
 * @param adminPhone    phone of the first admin, created at startup if it does not exist
 * @param adminPassword password of the first admin
 */
@ConfigurationProperties(prefix = "auth")
public record AuthProperties(String adminPhone, String adminPassword) {
}
