package com.farmsetu.entity.enums;

/**
 * Order lifecycle.
 *
 * Who may move an order into each status (enforced later in OrderService):
 *   PENDING          - system, when the buyer places the order
 *   ACCEPTED         - farmer
 *   REJECTED         - farmer (only from PENDING)
 *   PROCESSING       - farmer
 *   READY_FOR_PICKUP - farmer (pickup orders only)
 *   OUT_FOR_DELIVERY - farmer (farmer-delivery orders only)
 *   DELIVERED        - farmer
 *   CANCELLED        - buyer (PENDING / ACCEPTED), or farmer approval for later stages
 */
public enum OrderStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    PROCESSING,
    READY_FOR_PICKUP,
    OUT_FOR_DELIVERY,
    DELIVERED,
    CANCELLED
}
