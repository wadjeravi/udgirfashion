package com.texity.udgirfashion.user;

import com.texity.udgirfashion.user.AdminUserController.AddressRequest;
import com.texity.udgirfashion.user.AdminUserController.CreateUserRequest;
import com.texity.udgirfashion.user.AdminUserController.DeliveryPartnerRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class AdminUserService {

    private final AppUserRepository users;
    private final AddressRepository addresses;
    private final DeliveryPartnerRepository deliveryPartners;
    private final PasswordEncoder passwordEncoder;

    public AdminUserService(AppUserRepository users, AddressRepository addresses,
                            DeliveryPartnerRepository deliveryPartners, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.addresses = addresses;
        this.deliveryPartners = deliveryPartners;
        this.passwordEncoder = passwordEncoder;
    }

    /** Creates the user, their addresses and (for DELIVERY) the delivery partner row in one transaction. */
    @Transactional
    public UserDetails create(CreateUserRequest request, Long createdBy) {
        String role = request.role().toUpperCase(Locale.ROOT);
        String phone = request.phone().strip();
        String email = blankToNull(request.email());
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
        }
        validate(request, role);
        if (users.existsByPhone(phone)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with phone " + phone + " already exists");
        }
        if (email != null && users.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with email " + email + " already exists");
        }

        AppUser user = new AppUser();
        user.setPhone(phone);
        user.setEmail(email);
        user.setFirstName(blankToNull(request.firstName()));
        user.setLastName(blankToNull(request.lastName()));
        user.setRole(role);
        user.setStatus(request.status() == null ? AppUser.STATUS_ACTIVE : request.status().toUpperCase(Locale.ROOT));
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        user.setCreatedBy(createdBy);
        user.setUpdatedBy(createdBy);
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Another request took the same phone or email between the check and the insert.
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A user with this phone or email already exists", e);
        }

        List<Address> savedAddresses = saveAddresses(user, request.addresses(), createdBy);
        DeliveryPartner partner = isDelivery(role)
                ? saveDeliveryPartner(user, request.deliveryPartner(), createdBy)
                : null;
        return new UserDetails(user, savedAddresses, partner);
    }

    @Transactional(readOnly = true)
    public List<AppUser> list(String role) {
        if (role == null || role.isBlank()) {
            return users.findAllByOrderByIdDesc();
        }
        return users.findByRoleOrderByIdDesc(checkRole(role.toUpperCase(Locale.ROOT)));
    }

    @Transactional(readOnly = true)
    public UserDetails get(Long id) {
        AppUser user = users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return new UserDetails(user, addresses.findByUserIdAndDeletedFalseOrderByIdAsc(id),
                deliveryPartners.findById(id).orElse(null));
    }

    private void validate(CreateUserRequest request, String role) {
        checkRole(role);
        if (request.status() != null) {
            String status = request.status().toUpperCase(Locale.ROOT);
            if (!status.equals(AppUser.STATUS_ACTIVE) && !status.equals(AppUser.STATUS_INACTIVE)) {
                throw badRequest("status must be ACTIVE or INACTIVE");
            }
        }
        String password = request.password();
        boolean hasPassword = password != null && !password.isBlank();
        if (AppUser.ROLE_ADMIN.equals(role) && !hasPassword) {
            throw badRequest("An ADMIN needs a password to log in");
        }
        // 72 bytes is the most that BCrypt accepts.
        if (hasPassword && password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw badRequest("password must be at most 72 bytes");
        }
        if (request.deliveryPartner() != null && !isDelivery(role)) {
            throw badRequest("deliveryPartner details can only be sent for role DELIVERY");
        }
        if (request.deliveryPartner() != null && request.deliveryPartner().vehicleType() != null
                && !DeliveryPartner.VEHICLE_TYPES.contains(
                        request.deliveryPartner().vehicleType().toUpperCase(Locale.ROOT))) {
            throw badRequest("vehicleType must be one of " + DeliveryPartner.VEHICLE_TYPES);
        }
        List<AddressRequest> list = Optional.ofNullable(request.addresses()).orElse(List.of());
        if (list.stream().filter(a -> Boolean.TRUE.equals(a.isDefault())).count() > 1) {
            throw badRequest("Only one address can be the default");
        }
    }

    private List<Address> saveAddresses(AppUser user, List<AddressRequest> requests, Long createdBy) {
        if (requests == null || requests.isEmpty()) {
            return List.of();
        }
        // If no address is marked as default, the first one becomes the default.
        boolean anyDefault = requests.stream().anyMatch(a -> Boolean.TRUE.equals(a.isDefault()));
        List<Address> saved = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            AddressRequest r = requests.get(i);
            Address a = new Address();
            a.setUserId(user.getId());
            // Contact defaults to the user when left out.
            a.setContactFirstName(Optional.ofNullable(blankToNull(r.contactFirstName()))
                    .orElseGet(() -> Optional.ofNullable(user.getFirstName())
                            .orElseThrow(() -> badRequest("addresses[].contactFirstName is required "
                                    + "when the user has no firstName"))));
            a.setContactLastName(r.contactFirstName() == null && r.contactLastName() == null
                    ? user.getLastName() : blankToNull(r.contactLastName()));
            a.setContactPhone(Optional.ofNullable(blankToNull(r.contactPhone())).orElse(user.getPhone()));
            a.setAddressLine1(r.addressLine1().strip());
            a.setAddressLine2(blankToNull(r.addressLine2()));
            a.setLandmark(blankToNull(r.landmark()));
            a.setCity(r.city().strip());
            a.setState(r.state().strip());
            a.setStateCode(r.stateCode());
            a.setPincode(r.pincode());
            a.setLat(r.lat());
            a.setLng(r.lng());
            a.setDefaultAddress(anyDefault ? Boolean.TRUE.equals(r.isDefault()) : i == 0);
            a.setCreatedBy(createdBy);
            a.setUpdatedBy(createdBy);
            saved.add(a);
        }
        return addresses.saveAll(saved);
    }

    private DeliveryPartner saveDeliveryPartner(AppUser user, DeliveryPartnerRequest r, Long createdBy) {
        DeliveryPartner p = new DeliveryPartner();
        p.setUserId(user.getId());
        if (r != null) {
            p.setVehicleType(r.vehicleType() == null ? null : r.vehicleType().toUpperCase(Locale.ROOT));
            p.setVehicleNo(blankToNull(r.vehicleNo()));
            p.setBasePincode(blankToNull(r.basePincode()));
            p.setAvailable(Boolean.TRUE.equals(r.available()));
            if (r.payoutPerDelivery() != null) {
                p.setPayoutPerDelivery(r.payoutPerDelivery());
            }
        }
        p.setCreatedBy(createdBy);
        p.setUpdatedBy(createdBy);
        return deliveryPartners.save(p);
    }

    private static boolean isDelivery(String role) {
        return AppUser.ROLE_DELIVERY.equals(role);
    }

    private static String checkRole(String role) {
        if (!AppUser.ROLES.contains(role)) {
            throw badRequest("role must be one of " + AppUser.ROLES);
        }
        return role;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public record UserDetails(AppUser user, List<Address> addresses, DeliveryPartner deliveryPartner) {
    }
}
