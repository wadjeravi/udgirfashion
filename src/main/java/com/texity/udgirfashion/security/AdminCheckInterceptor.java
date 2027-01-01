package com.texity.udgirfashion.security;

import com.texity.udgirfashion.user.AppUser;
import com.texity.udgirfashion.user.AppUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Runs before every /api/admin/** endpoint: the request must carry an adminId param, and that user must be
 * an active admin. The user is read on every request, so a blocked admin loses access at once.
 */
@Component
public class AdminCheckInterceptor implements HandlerInterceptor {

    public static final String ADMIN_ID_PARAM = "adminId";

    private final AppUserRepository users;

    public AdminCheckInterceptor(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String value = request.getParameter(ADMIN_ID_PARAM);
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The adminId param is required");
        }
        long adminId;
        try {
            adminId = Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "adminId must be a number");
        }
        if (!users.findById(adminId).map(AppUser::isActiveAdmin).orElse(false)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User " + adminId + " is not an active admin");
        }
        return true;
    }
}
