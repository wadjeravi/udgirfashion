package com.texity.udgirfashion.dev;

import com.texity.udgirfashion.auth.service.JwtService;
import com.texity.udgirfashion.common.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

/**
 * LOCAL TESTING ONLY. Gives any token you ask for, so APIs can be tried before OTP login exists.
 * Exists only with the "local" profile AND app.dev-tools.enabled=true. Delete it once auth is built.
 */
@RestController
@Profile("local")
@ConditionalOnProperty(name = "app.dev-tools.enabled", havingValue = "true")
@RequestMapping("/api/dev")
public class DevTokenController {

    private final JwtService jwt;

    public DevTokenController(JwtService jwt) {
        this.jwt = jwt;
    }

    public record TokenRequest(@NotNull Long userId,
                               @NotNull @Pattern(regexp = "CUSTOMER|MERCHANT|DELIVERY|ADMIN") String role,
                               Long merchantId) {
    }

    @PostMapping("/token")
    public ApiResponse<Map<String, String>> token(@Valid @RequestBody TokenRequest req) {
        return ApiResponse.ok(Map.of("accessToken", jwt.issue(req.userId(), req.role(), req.merchantId(), Duration.ofHours(12))));
    }
}
