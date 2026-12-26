package com.farmsetu.dto;

import com.farmsetu.entity.enums.Unit;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class ProductDtos {

    private ProductDtos() {
    }

    public record ProductRequest(
            @NotBlank(message = "Crop name is required") @Size(max = 120) String name,
            @NotNull(message = "Choose a category") Long categoryId,
            @Size(max = 1000) String description,
            @NotNull(message = "Quantity is required")
            @DecimalMin(value = "0.001", message = "Quantity must be greater than zero")
            @DecimalMax(value = "9999999", message = "Quantity is too large") BigDecimal quantity,
            @NotNull(message = "Choose a unit") Unit unit,
            @NotNull(message = "Price is required")
            @DecimalMin(value = "0.01", message = "Price must be greater than zero")
            @DecimalMax(value = "9999999", message = "Price is too large") BigDecimal pricePerUnit,
            @NotNull(message = "Harvest date is required") LocalDate harvestDate,
            @NotNull(message = "Expiry date is required") LocalDate expiryDate,
            @Min(value = 0, message = "Discount cannot be negative")
            @Max(value = 90, message = "Discount cannot exceed 90%") Integer discountPercent,
            @NotNull(message = "Choose the farm location") Long addressId) {
    }

    public record AvailabilityRequest(@NotNull Boolean available) {
    }

    public record DiscountRequest(
            @NotNull(message = "Discount is required")
            @Min(value = 0, message = "Discount cannot be negative")
            @Max(value = 90, message = "Discount cannot exceed 90%") Integer discountPercent) {
    }

    /** Public farmer page: no mobile number, no street address. */
    public record FarmerPublicDto(Long id, String name, String farmName, String bio, BigDecimal ratingAverage,
                                  int ratingCount, String state, String district, long activeProducts) {
    }

    public record CategoryDto(Long id, String name, int defaultShelfLifeDays) {
    }

    public record FarmerSummary(Long id, String name, String farmName, BigDecimal ratingAverage, int ratingCount) {
    }

    /**
     * freshness: FRESH | APPROACHING | PRIORITY_SALE | EXPIRED
     * status:    AVAILABLE | UNAVAILABLE | SOLD_OUT | EXPIRED | REMOVED  (what the buyer/farmer sees)
     */
    public record ProductDto(Long id, String name, String description, Long categoryId, String categoryName,
                             String imageUrl, BigDecimal availableQuantity, String unit, String unitLabel,
                             BigDecimal pricePerUnit, int discountPercent, BigDecimal effectivePrice,
                             LocalDate harvestDate, LocalDate expiryDate, long daysLeft, String freshness,
                             String status, boolean purchasable, FarmerSummary farmer,
                             CommonDtos.AddressDto location, Double distanceKm,
                             BigDecimal ratingAverage, int ratingCount) {
    }
}
