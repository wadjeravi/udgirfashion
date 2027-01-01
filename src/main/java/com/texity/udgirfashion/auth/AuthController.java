package com.texity.udgirfashion.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Login")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Admin login with phone and password",
            description = "Returns the admin's id. Send it as the adminId param to every /api/admin/** endpoint.")
    @PostMapping("/admin/login")
    public AuthService.AdminLogin loginAdmin(@Valid @RequestBody LoginRequest request) {
        return authService.loginAdmin(request.phone(), request.password());
    }

    public record LoginRequest(@NotBlank @Size(max = 15) String phone, @NotBlank @Size(max = 72) String password) {

        /** Keeps the password out of logs. */
        @Override
        public String toString() {
            return "LoginRequest[phone=" + phone + "]";
        }
    }
}
