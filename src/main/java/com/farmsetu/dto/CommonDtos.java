package com.farmsetu.dto;

import com.farmsetu.entity.enums.BuyerCategory;
import com.farmsetu.entity.enums.ReportTargetType;
import com.farmsetu.entity.enums.Role;
import com.farmsetu.entity.enums.UserStatus;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Small request/response objects shared by several controllers. */
public final class CommonDtos {

    private CommonDtos() {
    }

    public record AddressRequest(
            @Size(max = 50) String label,
            @Size(max = 255) String addressLine,
            @NotBlank(message = "State is required") @Size(max = 80) String state,
            @NotBlank(message = "District is required") @Size(max = 80) String district,
            @Size(max = 80) String mandal,
            @Size(max = 80) String village,
            @NotBlank(message = "PIN code is required") @Pattern(regexp = "^\\d{6}$", message = "PIN code must be 6 digits") String pinCode,
            @DecimalMin(value = "-90.0", message = "Invalid latitude") @DecimalMax(value = "90.0", message = "Invalid latitude") BigDecimal latitude,
            @DecimalMin(value = "-180.0", message = "Invalid longitude") @DecimalMax(value = "180.0", message = "Invalid longitude") BigDecimal longitude,
            Boolean makeDefault) {
    }

    public record AddressDto(Long id, String label, String addressLine, String state, String district,
                             String mandal, String village, String pinCode, BigDecimal latitude,
                             BigDecimal longitude, boolean defaultAddress) {
    }

    public record UserDto(Long id, String fullName, String mobile, String email, Role role, UserStatus status) {
    }

    /** The other side of an order (name always, mobile only while the order is still active). */
    public record PartyDto(Long id, String name, String mobile) {
    }

    public record ProfileDto(UserDto user, String farmName, String bio, BigDecimal ratingAverage, int ratingCount,
                             BuyerCategory buyerCategory, String buyerCategoryLabel, String businessName,
                             List<AddressDto> addresses) {
    }

    public record ProfileUpdateRequest(
            @NotBlank(message = "Name is required") @Size(max = 100) String fullName,
            @Email(message = "Enter a valid e-mail address") @Size(max = 150) String email,
            @Size(max = 150) String farmName,
            @Size(max = 1000) String bio,
            BuyerCategory buyerCategory,
            @Size(max = 150) String businessName) {
    }

    public record PasswordChangeRequest(
            @NotBlank(message = "Current password is required") String currentPassword,
            @NotBlank @Size(min = 8, max = 72, message = "New password must be 8 to 72 characters") String newPassword) {
    }

    public record NotificationDto(Long id, String message, String link, boolean read, LocalDateTime createdAt) {
    }

    public record MessageResponse(String message) {
    }

    public record ContactRequest(
            @NotBlank(message = "Name is required") @Size(max = 100) String name,
            @NotBlank(message = "E-mail is required") @Email(message = "Enter a valid e-mail address") @Size(max = 150) String email,
            @NotBlank(message = "Message is required") @Size(max = 2000) String message) {
    }

    public record ReportRequest(
            @NotNull(message = "Report target type is required") ReportTargetType targetType,
            @NotNull(message = "Report target is required") Long targetId,
            @NotBlank(message = "Please explain the problem") @Size(max = 1000) String reason) {
    }
}
