package com.farmsetu.dto;

import com.farmsetu.entity.enums.ProductStatus;
import com.farmsetu.entity.enums.ReportStatus;
import com.farmsetu.entity.enums.ReportTargetType;
import com.farmsetu.entity.enums.UserStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record UserStatusRequest(@NotNull(message = "Choose a status") UserStatus status) {
    }

    public record ProductStatusRequest(@NotNull(message = "Choose a status") ProductStatus status) {
    }

    public record ReportResolveRequest(
            @NotNull(message = "Choose RESOLVED or DISMISSED") ReportStatus status,
            @Size(max = 1000) String note,
            Boolean removeTarget) {
    }

    public record AdminUserDto(Long id, String fullName, String mobile, String email, String role, String status,
                               LocalDateTime createdAt, String location, String farmName, String buyerCategory,
                               String businessName, long productCount, long orderCount, long cancelledOrders,
                               BigDecimal ratingAverage) {
    }

    public record ReportDto(Long id, String reporterName, ReportTargetType targetType, Long targetId,
                            String targetLabel, String reason, ReportStatus status, String resolutionNote,
                            LocalDateTime createdAt) {
    }

    public record ContactMessageDto(Long id, String name, String email, String message, LocalDateTime createdAt) {
    }

    public record AdminStats(long farmers, long buyers, long products, long availableProducts, long orders,
                             long pendingOrders, long deliveredOrders, long cancelledOrders,
                             BigDecimal salesValue, BigDecimal paymentCollected, long openReports) {
    }
}
