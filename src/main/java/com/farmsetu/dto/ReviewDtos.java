package com.farmsetu.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class ReviewDtos {

    private ReviewDtos() {
    }

    public record ReviewRequest(
            @NotNull(message = "Choose the purchased item") Long orderItemId,
            @NotNull(message = "Rating is required")
            @Min(value = 1, message = "Rating must be 1 to 5") @Max(value = 5, message = "Rating must be 1 to 5") Integer rating,
            @Size(max = 1000) String comment) {
    }

    public record ReviewDto(Long id, int rating, String comment, String buyerName, Long productId,
                            String productName, LocalDateTime createdAt) {
    }
}
