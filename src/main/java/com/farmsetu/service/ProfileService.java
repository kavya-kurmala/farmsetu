package com.farmsetu.service;

import com.farmsetu.dto.CommonDtos.*;
import com.farmsetu.entity.Address;
import com.farmsetu.entity.BuyerProfile;
import com.farmsetu.entity.FarmerProfile;
import com.farmsetu.entity.User;
import com.farmsetu.entity.enums.Role;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.AddressRepository;
import com.farmsetu.repository.BuyerProfileRepository;
import com.farmsetu.repository.FarmerProfileRepository;
import com.farmsetu.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProfileService {

    private final UserRepository users;
    private final FarmerProfileRepository farmerProfiles;
    private final BuyerProfileRepository buyerProfiles;
    private final AddressRepository addresses;
    private final PasswordEncoder passwordEncoder;

    public ProfileService(UserRepository users, FarmerProfileRepository farmerProfiles,
                          BuyerProfileRepository buyerProfiles, AddressRepository addresses,
                          PasswordEncoder passwordEncoder) {
        this.users = users;
        this.farmerProfiles = farmerProfiles;
        this.buyerProfiles = buyerProfiles;
        this.addresses = addresses;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public ProfileDto get(Long userId) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found."));
        String farmName = null;
        String bio = null;
        BigDecimal ratingAverage = BigDecimal.ZERO;
        int ratingCount = 0;
        var category = (com.farmsetu.entity.enums.BuyerCategory) null;
        String businessName = null;

        if (user.getRole() == Role.FARMER) {
            FarmerProfile fp = farmerProfiles.findByUserId(userId).orElse(null);
            if (fp != null) {
                farmName = fp.getFarmName();
                bio = fp.getBio();
                ratingAverage = fp.getRatingAverage();
                ratingCount = fp.getRatingCount();
            }
        } else if (user.getRole() == Role.BUYER) {
            BuyerProfile bp = buyerProfiles.findByUserId(userId).orElse(null);
            if (bp != null) {
                category = bp.getBuyerCategory();
                businessName = bp.getBusinessName();
            }
        }
        return new ProfileDto(Mappers.user(user), farmName, bio, ratingAverage, ratingCount, category,
                category == null ? null : category.getLabel(), businessName, listAddresses(userId));
    }

    @Transactional
    public ProfileDto update(Long userId, ProfileUpdateRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found."));
        String email = AuthService.blankToNull(req.email());
        if (email != null) {
            email = email.toLowerCase();
            String finalEmail = email;
            users.findByEmail(email).filter(other -> !other.getId().equals(userId)).ifPresent(other -> {
                throw ApiException.conflict("This e-mail address is already used by another account: " + finalEmail);
            });
        }
        user.setFullName(req.fullName().trim());
        user.setEmail(email);

        if (user.getRole() == Role.FARMER) {
            FarmerProfile fp = farmerProfiles.findByUserId(userId).orElseGet(() -> {
                FarmerProfile created = new FarmerProfile();
                created.setUser(user);
                return created;
            });
            fp.setFarmName(AuthService.blankToNull(req.farmName()));
            fp.setBio(AuthService.blankToNull(req.bio()));
            farmerProfiles.save(fp);
        } else if (user.getRole() == Role.BUYER) {
            BuyerProfile bp = buyerProfiles.findByUserId(userId)
                    .orElseThrow(() -> ApiException.notFound("Buyer profile not found."));
            if (req.buyerCategory() != null) {
                bp.setBuyerCategory(req.buyerCategory());
            }
            bp.setBusinessName(AuthService.blankToNull(req.businessName()));
        }
        return get(userId);
    }

    @Transactional
    public void changePassword(Long userId, PasswordChangeRequest req) {
        User user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found."));
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Your current password is incorrect.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
    }

    // ---------------------------------------------------------------- addresses

    @Transactional(readOnly = true)
    public List<AddressDto> listAddresses(Long userId) {
        return addresses.findByUserId(userId).stream()
                .sorted((a, b) -> Boolean.compare(b.isDefaultAddress(), a.isDefaultAddress()))
                .map(a -> Mappers.address(a, true))
                .toList();
    }

    @Transactional
    public AddressDto addAddress(Long userId, AddressRequest req) {
        AuthService.validateCoordinates(req);
        Address a = new Address();
        a.setUser(users.getReferenceById(userId));
        AuthService.applyAddress(a, req);
        boolean first = addresses.findByUserId(userId).isEmpty();
        boolean makeDefault = first || Boolean.TRUE.equals(req.makeDefault());
        if (makeDefault) {
            clearDefaults(userId);
        }
        a.setDefaultAddress(makeDefault);
        return Mappers.address(addresses.save(a), true);
    }

    @Transactional
    public AddressDto updateAddress(Long userId, Long addressId, AddressRequest req) {
        AuthService.validateCoordinates(req);
        Address a = addresses.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> ApiException.notFound("Address not found."));
        AuthService.applyAddress(a, req);
        if (Boolean.TRUE.equals(req.makeDefault()) && !a.isDefaultAddress()) {
            clearDefaults(userId);
            a.setDefaultAddress(true);
        }
        return Mappers.address(a, true);
    }

    private void clearDefaults(Long userId) {
        for (Address other : addresses.findByUserId(userId)) {
            if (other.isDefaultAddress()) {
                other.setDefaultAddress(false);
            }
        }
    }
}
