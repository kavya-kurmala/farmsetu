package com.farmsetu.dto;

import com.farmsetu.entity.enums.DeliveryType;
import com.farmsetu.entity.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record CheckoutRequest(
            @NotNull(message = "Choose delivery or pickup") DeliveryType deliveryType,
            Long addressId,
            @Size(max = 500) String note) {
    }

    public record CancelRequest(@Size(max = 500) String reason) {
    }

    public record StatusUpdateRequest(
            @NotNull(message = "Choose the new status") OrderStatus status,
            @Size(max = 500) String note) {
    }

    public record CancellationDecisionRequest(@NotNull Boolean approve, @Size(max = 500) String note) {
    }

    public record OrderItemDto(Long id, Long productId, String productName, String imageUrl, String unit,
                               String unitLabel, BigDecimal quantity, BigDecimal unitPrice,
                               BigDecimal lineTotal, boolean reviewed) {
    }

    public record PaymentDto(String method, String status, BigDecimal amount, LocalDateTime paidAt,
                             String receiptNumber) {
    }

    public record HistoryDto(String fromStatus, String toStatus, String changedBy, String note,
                             LocalDateTime changedAt) {
    }

    /**
     * farmerActions: what the farmer can do next. Each entry is either a target status
     * (ACCEPTED, REJECTED, PROCESSING, READY_FOR_PICKUP, OUT_FOR_DELIVERY, DELIVERED) or one of
     * MARK_PAID, APPROVE_CANCEL, DECLINE_CANCEL.
     * buyerAction: null, CANCEL (immediate) or REQUEST_CANCEL (needs the farmer's approval).
     */
    public record OrderDto(Long id, String orderNumber, String status, String deliveryType, BigDecimal totalAmount,
                           String buyerNote, String cancelReason, boolean cancelRequested,
                           LocalDateTime createdAt, LocalDateTime updatedAt,
                           CommonDtos.PartyDto buyer, CommonDtos.PartyDto farmer,
                           CommonDtos.AddressDto deliveryAddress, CommonDtos.AddressDto pickupLocation,
                           List<OrderItemDto> items, PaymentDto payment, List<HistoryDto> history,
                           List<String> farmerActions, String buyerAction) {
    }

    public record FarmerStats(long pendingOrders, long activeOrders, long deliveredOrders, BigDecimal salesValue,
                              BigDecimal paymentReceived, long totalProducts, long activeProducts,
                              long sellSoonProducts) {
    }

    public record BuyerStats(long activeOrders, long totalOrders, long deliveredOrders, BigDecimal totalSpent,
                             int cartItems) {
    }
}
