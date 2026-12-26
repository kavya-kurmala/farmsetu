package com.farmsetu.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public final class CartDtos {

    private CartDtos() {
    }

    public record CartAddRequest(
            @NotNull(message = "Choose a product") Long productId,
            @NotNull(message = "Quantity is required")
            @DecimalMin(value = "0.001", message = "Quantity must be greater than zero")
            @DecimalMax(value = "9999999", message = "Quantity is too large") BigDecimal quantity) {
    }

    public record CartUpdateRequest(
            @NotNull(message = "Quantity is required")
            @DecimalMin(value = "0.001", message = "Quantity must be greater than zero")
            @DecimalMax(value = "9999999", message = "Quantity is too large") BigDecimal quantity) {
    }

    /** problem is null when the line can be ordered, otherwise a message such as "Only 4 kg left". */
    public record CartItemDto(Long id, ProductDtos.ProductDto product, BigDecimal quantity,
                              BigDecimal unitPrice, BigDecimal lineTotal, String problem) {
    }

    public record CartDto(List<CartItemDto> items, BigDecimal total, boolean hasProblems, int farmerCount) {
    }
}
