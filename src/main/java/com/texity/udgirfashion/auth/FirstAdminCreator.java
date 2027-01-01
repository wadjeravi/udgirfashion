package com.texity.udgirfashion.auth;

import com.texity.udgirfashion.user.AppUser;
import com.texity.udgirfashion.user.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/** Creates the first admin from ADMIN_PHONE and ADMIN_PASSWORD. Never changes a user that already exists. */
@Component
public class FirstAdminCreator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FirstAdminCreator.class);

    private final AuthProperties props;
    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;

    public FirstAdminCreator(AuthProperties props, AppUserRepository users, PasswordEncoder passwordEncoder) {
        this.props = props;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        String phone = props.adminPhone();
        String password = props.adminPassword();
        if (phone == null || phone.isBlank() || password == null || password.isBlank()) {
            return;
        }
        if (!phone.matches("\\d{10}")) {
            throw new IllegalStateException("ADMIN_PHONE must be 10 digits, without +91");
        }
        // 72 bytes is the most that BCrypt accepts.
        if (password.length() < 10 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("ADMIN_PASSWORD must be 10 to 72 characters");
        }
        users.findByPhone(phone).ifPresentOrElse(user -> {
            if (!user.isActiveAdmin()) {
                log.warn("ADMIN_PHONE belongs to a user who is not an active admin; nothing was changed");
            }
        }, () -> {
            AppUser admin = new AppUser();
            admin.setPhone(phone);
            admin.setPasswordHash(passwordEncoder.encode(password));
            admin.setFirstName("Admin");
            admin.setRole(AppUser.ROLE_ADMIN);
            users.save(admin);
            log.info("Created the first admin user");
        });
    }
}
