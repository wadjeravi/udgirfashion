package com.texity.udgirfashion.common.security;

import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CurrentUserProvider {

    public Optional<CurrentUser> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            return Optional.empty();
        }
        try {
            long userId = Long.parseLong(jwt.getSubject());
            Object merchant = jwt.getClaims().get("merchantId");
            Long merchantId = merchant instanceof Number n ? n.longValue() : null;
            return Optional.of(new CurrentUser(userId, jwt.getClaimAsString("role"), merchantId));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    public CurrentUser get() {
        return find().orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    /** The caller's merchant id. Merchant users without one in their token are refused. */
    public CurrentUser requireMerchant() {
        CurrentUser user = get();
        if (!"MERCHANT".equals(user.role()) || user.merchantId() == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return user;
    }
}
