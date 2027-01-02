package com.texity.udgirfashion.common.security;

import com.texity.udgirfashion.common.exception.BusinessException;
import com.texity.udgirfashion.common.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CurrentUserProvider {

    public Optional<CurrentUser> find() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof CurrentUser user ? Optional.of(user) : Optional.empty();
    }

    public CurrentUser get() {
        return find().orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED));
    }

    /** The caller's merchant id. Users without a store are refused. */
    public CurrentUser requireMerchant() {
        CurrentUser user = get();
        if (!"MERCHANT".equals(user.role()) || user.merchantId() == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return user;
    }
}
