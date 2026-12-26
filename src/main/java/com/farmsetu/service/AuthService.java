package com.farmsetu.service;

import com.farmsetu.dto.AuthDtos.RegisterRequest;
import com.farmsetu.dto.CommonDtos.AddressRequest;
import com.farmsetu.entity.*;
import com.farmsetu.entity.enums.Role;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository users;
    private final FarmerProfileRepository farmerProfiles;
    private final BuyerProfileRepository buyerProfiles;
    private final AddressRepository addresses;
    private final CartRepository carts;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository users, FarmerProfileRepository farmerProfiles,
                       BuyerProfileRepository buyerProfiles, AddressRepository addresses,
                       CartRepository carts, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.farmerProfiles = farmerProfiles;
        this.buyerProfiles = buyerProfiles;
        this.addresses = addresses;
        this.carts = carts;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(RegisterRequest req) {
        if (req.role() != Role.FARMER && req.role() != Role.BUYER) {
            throw ApiException.badRequest("You can register only as a Farmer or a Buyer.");
        }
        String mobile = req.mobile().trim();
        String email = req.email() == null || req.email().isBlank() ? null : req.email().trim().toLowerCase();

        if (users.existsByMobile(mobile)) {
            throw ApiException.conflict("This mobile number is already registered. Please log in.");
        }
        if (email != null && users.existsByEmail(email)) {
            throw ApiException.conflict("This e-mail address is already registered. Please log in.");
        }
        if (req.role() == Role.BUYER && req.buyerCategory() == null) {
            throw ApiException.badRequest("Please choose your buyer category.");
        }
        validateCoordinates(req.address());

        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setMobile(mobile);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(req.role());
        user = users.save(user);

        if (req.role() == Role.FARMER) {
            FarmerProfile profile = new FarmerProfile();
            profile.setUser(user);
            profile.setFarmName(blankToNull(req.farmName()));
            farmerProfiles.save(profile);
        } else {
            BuyerProfile profile = new BuyerProfile();
            profile.setUser(user);
            profile.setBuyerCategory(req.buyerCategory());
            profile.setBusinessName(blankToNull(req.businessName()));
            buyerProfiles.save(profile);

            Cart cart = new Cart();
            cart.setBuyer(user);
            carts.save(cart);
        }

        Address address = new Address();
        address.setUser(user);
        applyAddress(address, req.address());
        address.setDefaultAddress(true);
        addresses.save(address);
        return user;
    }

    /** Copies the form fields onto an address entity (shared with ProfileService). */
    static void applyAddress(Address a, AddressRequest r) {
        a.setLabel(blankToNull(r.label()));
        a.setAddressLine(blankToNull(r.addressLine()));
        a.setState(r.state().trim());
        a.setDistrict(r.district().trim());
        a.setMandal(blankToNull(r.mandal()));
        a.setVillage(blankToNull(r.village()));
        a.setPinCode(r.pinCode().trim());
        a.setLatitude(r.latitude());
        a.setLongitude(r.longitude());
    }

    static void validateCoordinates(AddressRequest r) {
        if ((r.latitude() == null) != (r.longitude() == null)) {
            throw ApiException.badRequest("Provide both latitude and longitude, or neither.");
        }
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
