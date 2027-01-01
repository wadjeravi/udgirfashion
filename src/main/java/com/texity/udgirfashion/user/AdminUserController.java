package com.texity.udgirfashion.user;

import com.texity.udgirfashion.user.AdminUserService.UserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Creates users of any role. OPEN TO EVERYONE FOR NOW: WebConfig leaves /api/admin/users/** out of
 * AdminCheckInterceptor. Put it back behind the admin check when security is added.
 */
@RestController
@RequestMapping("/api/admin/users")
@Tag(name = "Admin: users", description = "Create and view users of any role. No security yet.")
public class AdminUserController {

    private final AdminUserService userService;

    public AdminUserController(AdminUserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "Create a user",
            description = "Role is CUSTOMER, MERCHANT, DELIVERY or ADMIN. Addresses are optional. "
                    + "deliveryPartner is only for DELIVERY; a DELIVERY user always gets a delivery partner row.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest request,
                               @Parameter(description = "Optional: id of the user doing this, saved as created_by")
                               @RequestParam(required = false) Long createdBy) {
        return toResponse(userService.create(request, createdBy));
    }

    @Operation(summary = "List users, newest first", description = "Without addresses or delivery details.")
    @GetMapping
    public List<UserSummary> list(@Parameter(description = "Optional: CUSTOMER, MERCHANT, DELIVERY or ADMIN")
                                  @RequestParam(required = false) String role) {
        return userService.list(role).stream().map(AdminUserController::toSummary).toList();
    }

    @Operation(summary = "One user with their addresses and delivery details")
    @GetMapping("/{id}")
    public UserResponse get(@PathVariable Long id) {
        return toResponse(userService.get(id));
    }

    private static UserSummary toSummary(AppUser u) {
        return new UserSummary(u.getId(), u.getPhone(), u.getEmail(), u.getFirstName(), u.getLastName(),
                u.getRole(), u.getStatus(), u.getPasswordHash() != null, u.getCreatedAt(), u.getCreatedBy());
    }

    private static UserResponse toResponse(UserDetails d) {
        List<AddressResponse> addresses = d.addresses().stream()
                .map(a -> new AddressResponse(a.getId(), a.getContactFirstName(), a.getContactLastName(),
                        a.getContactPhone(), a.getAddressLine1(), a.getAddressLine2(), a.getLandmark(), a.getCity(),
                        a.getState(), a.getStateCode(), a.getPincode(), a.getLat(), a.getLng(),
                        a.isDefaultAddress()))
                .toList();
        DeliveryPartner p = d.deliveryPartner();
        DeliveryPartnerResponse partner = p == null ? null : new DeliveryPartnerResponse(
                p.getVehicleType(), p.getVehicleNo(), p.getBasePincode(), p.isAvailable(), p.getPayoutPerDelivery());
        return new UserResponse(toSummary(d.user()), addresses, partner);
    }

    // ---------------------------------------------------------------- requests

    public record CreateUserRequest(
            @Schema(example = "9876543210", description = "10 digits, without +91")
            @NotBlank @Pattern(regexp = "\\d{10}", message = "must be 10 digits, without +91") String phone,
            @Schema(example = "ramesh@example.com") @Email @Size(max = 255) String email,
            @Schema(example = "Ramesh") @Size(max = 60) String firstName,
            @Schema(example = "Patil") @Size(max = 60) String lastName,
            @Schema(example = "CUSTOMER", allowableValues = {"CUSTOMER", "MERCHANT", "DELIVERY", "ADMIN"})
            @NotBlank String role,
            @Schema(example = "ACTIVE", allowableValues = {"ACTIVE", "INACTIVE"}, description = "Default ACTIVE")
            String status,
            @Schema(example = "secret-pass-123",
                    description = "Required for ADMIN. Leave out for users who log in with an OTP.")
            @Size(min = 10, max = 72) String password,
            List<@Valid AddressRequest> addresses,
            @Valid DeliveryPartnerRequest deliveryPartner) {
    }

    public record AddressRequest(
            @Schema(example = "Ramesh", description = "Defaults to the user's first name")
            @Size(max = 60) String contactFirstName,
            @Schema(example = "Patil", description = "Defaults to the user's last name") @Size(max = 60)
            String contactLastName,
            @Schema(example = "9876543210", description = "Defaults to the user's phone")
            @Pattern(regexp = "\\d{10}", message = "must be 10 digits, without +91") String contactPhone,
            @Schema(example = "House 12, Shivaji Nagar") @NotBlank @Size(max = 255) String addressLine1,
            @Schema(example = "Near bus stand") @Size(max = 255) String addressLine2,
            @Schema(example = "Opposite Hanuman temple") @Size(max = 120) String landmark,
            @Schema(example = "Udgir") @NotBlank @Size(max = 80) String city,
            @Schema(example = "Maharashtra") @NotBlank @Size(max = 80) String state,
            @Schema(example = "27", description = "GST state code")
            @NotBlank @Pattern(regexp = "\\d{2}", message = "must be 2 digits") String stateCode,
            @Schema(example = "413517") @NotBlank @Pattern(regexp = "\\d{6}", message = "must be 6 digits")
            String pincode,
            @Schema(example = "18.392100") @DecimalMin("-90") @DecimalMax("90") @Digits(integer = 3, fraction = 6)
            BigDecimal lat,
            @Schema(example = "77.116500") @DecimalMin("-180") @DecimalMax("180") @Digits(integer = 3, fraction = 6)
            BigDecimal lng,
            @Schema(example = "true", description = "If none is marked, the first address is the default")
            Boolean isDefault) {
    }

    public record DeliveryPartnerRequest(
            @Schema(example = "BIKE", allowableValues = {"CYCLE", "BIKE", "SCOOTER", "VAN"}) String vehicleType,
            @Schema(example = "MH24AB1234") @Size(max = 15) String vehicleNo,
            @Schema(example = "413517") @Pattern(regexp = "\\d{6}", message = "must be 6 digits") String basePincode,
            @Schema(example = "false", description = "Default false") Boolean available,
            @Schema(example = "40.00", description = "Default 40.00")
            @DecimalMin("0") @Digits(integer = 6, fraction = 2) BigDecimal payoutPerDelivery) {
    }

    // ---------------------------------------------------------------- responses

    public record UserSummary(Long id, String phone, String email, String firstName, String lastName, String role,
                              String status, boolean hasPassword, Instant createdAt, Long createdBy) {
    }

    public record UserResponse(UserSummary user, List<AddressResponse> addresses,
                               DeliveryPartnerResponse deliveryPartner) {
    }

    public record AddressResponse(Long id, String contactFirstName, String contactLastName, String contactPhone,
                                  String addressLine1, String addressLine2, String landmark, String city,
                                  String state, String stateCode, String pincode, BigDecimal lat, BigDecimal lng,
                                  boolean isDefault) {
    }

    public record DeliveryPartnerResponse(String vehicleType, String vehicleNo, String basePincode,
                                          boolean available, BigDecimal payoutPerDelivery) {
    }
}
