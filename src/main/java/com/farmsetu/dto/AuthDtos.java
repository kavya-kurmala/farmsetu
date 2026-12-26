package com.farmsetu.dto;

import com.farmsetu.entity.enums.BuyerCategory;
import com.farmsetu.entity.enums.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record RegisterRequest(
            @NotNull(message = "Choose Farmer or Buyer") Role role,
            @NotBlank(message = "Name is required") @Size(max = 100) String fullName,
            @NotBlank(message = "Mobile number is required")
            @Pattern(regexp = "^[6-9]\\d{9}$", message = "Enter a valid 10-digit mobile number") String mobile,
            @Email(message = "Enter a valid e-mail address") @Size(max = 150) String email,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters") String password,
            BuyerCategory buyerCategory,
            @Size(max = 150) String businessName,
            @Size(max = 150) String farmName,
            @NotNull(message = "Location is required") @Valid CommonDtos.AddressRequest address) {
    }

    public record LoginRequest(
            @NotBlank(message = "Enter your mobile number or e-mail") String identifier,
            @NotBlank(message = "Enter your password") String password) {
    }

    public record MeResponse(boolean authenticated, CommonDtos.UserDto user) {
    }
}
