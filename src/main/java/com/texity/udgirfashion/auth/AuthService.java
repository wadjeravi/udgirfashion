package com.texity.udgirfashion.auth;

import com.texity.udgirfashion.user.AppUser;
import com.texity.udgirfashion.user.AppUserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.dummyHash = passwordEncoder.encode("no-such-user");
    }

    /** Checks the password and returns the admin's id, which the UI then sends as adminId to /api/admin/**. */
    public AdminLogin loginAdmin(String phone, String password) {
        AppUser user = users.findByPhone(phone)
                .filter(u -> u.isActiveAdmin() && u.getPasswordHash() != null)
                .orElse(null);
        // Always check a hash, so response time does not reveal which phones are admins.
        boolean matches = passwordEncoder.matches(password, user != null ? user.getPasswordHash() : dummyHash);
        if (user == null || !matches) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong phone number or password");
        }
        return new AdminLogin(user.getId(), user.getFirstName());
    }

    public record AdminLogin(Long adminId, String firstName) {
    }
}
