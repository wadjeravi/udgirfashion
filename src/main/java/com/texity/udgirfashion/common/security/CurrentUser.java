package com.texity.udgirfashion.common.security;

/** Who is calling. merchantId is null for users without a store. */
public record CurrentUser(long userId, String role, Long merchantId) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
