package com.texity.udgirfashion.common.security;

/** Who is calling, taken from the JWT: sub = user id, role, and merchantId for merchant users. */
public record CurrentUser(long userId, String role, Long merchantId) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
