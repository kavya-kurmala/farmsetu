package com.farmsetu.service;

import com.farmsetu.dto.CommonDtos.AddressDto;
import com.farmsetu.dto.CommonDtos.PartyDto;
import com.farmsetu.dto.OrderDtos.*;
import com.farmsetu.entity.*;
import com.farmsetu.entity.enums.*;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Order lifecycle, stock reservation and cancellation.
 *
 * Stock is reserved (taken out of the product's available quantity) the moment the order is
 * placed, using an atomic SQL update, and is put back when the order is rejected or cancelled.
 *
 * Who may do what:
 *   PENDING           farmer: ACCEPTED or REJECTED        buyer: cancel immediately
 *   ACCEPTED          farmer: PROCESSING                  buyer: cancel immediately
 *   PROCESSING        farmer: READY_FOR_PICKUP (pickup) or OUT_FOR_DELIVERY (delivery)
 *                                                          buyer: request cancel (farmer approves)
 *   READY / OUT       farmer: DELIVERED                   buyer: request cancel (farmer approves)
 *   DELIVERED         farmer: mark COD payment as PAID    buyer: review
 *   REJECTED / CANCELLED  final
 */
@Service
public class OrderService {

    public enum Viewer { BUYER, FARMER, ADMIN }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderRepository orders;
    private final OrderStatusHistoryRepository history;
    private final PaymentRepository payments;
    private final ProductRepository products;
    private final CartRepository carts;
    private final AddressRepository addresses;
    private final UserRepository users;
    private final ReviewRepository reviews;
    private final NotificationService notifications;

    public OrderService(OrderRepository orders, OrderStatusHistoryRepository history, PaymentRepository payments,
                        ProductRepository products, CartRepository carts, AddressRepository addresses,
                        UserRepository users, ReviewRepository reviews, NotificationService notifications) {
        this.orders = orders;
        this.history = history;
        this.payments = payments;
        this.products = products;
        this.carts = carts;
        this.addresses = addresses;
        this.users = users;
        this.reviews = reviews;
        this.notifications = notifications;
    }

    // =========================================================================== checkout

    /**
     * Turns the cart into one order per farmer. Everything happens in ONE transaction: if any
     * line cannot be reserved, nothing is ordered and no stock is taken.
     */
    @Transactional
    public List<OrderDto> checkout(Long buyerId, CheckoutRequest req) {
        Cart cart = carts.findByBuyerId(buyerId).orElseThrow(() -> ApiException.badRequest("Your cart is empty."));
        if (cart.getItems().isEmpty()) {
            throw ApiException.badRequest("Your cart is empty.");
        }
        Address deliveryAddress = null;
        if (req.deliveryType() == DeliveryType.FARMER_DELIVERY) {
            if (req.addressId() == null) {
                throw ApiException.badRequest("Choose a delivery address.");
            }
            deliveryAddress = addresses.findByIdAndUserId(req.addressId(), buyerId)
                    .orElseThrow(() -> ApiException.badRequest("Choose one of your own saved addresses."));
        }

        User buyer = users.getReferenceById(buyerId);
        LocalDate today = LocalDate.now();

        // group cart lines by farmer, keeping a stable order
        Map<Long, List<CartItem>> byFarmer = new LinkedHashMap<>();
        for (CartItem ci : cart.getItems()) {
            byFarmer.computeIfAbsent(ci.getProduct().getFarmer().getId(), k -> new ArrayList<>()).add(ci);
        }

        List<Order> created = new ArrayList<>();
        for (Map.Entry<Long, List<CartItem>> entry : byFarmer.entrySet()) {
            User farmer = entry.getValue().get(0).getProduct().getFarmer();
            if (farmer.getStatus() != UserStatus.ACTIVE) {
                throw ApiException.badRequest("A farmer in your cart is not accepting orders right now. "
                        + "Remove those items and try again.");
            }
            Order order = new Order();
            order.setOrderNumber(newOrderNumber());
            order.setBuyer(buyer);
            order.setFarmer(farmer);
            order.setDeliveryType(req.deliveryType());
            order.setDeliveryAddress(deliveryAddress);
            order.setBuyerNote(AuthService.blankToNull(req.note()));
            order.setStatus(OrderStatus.PENDING);

            BigDecimal total = BigDecimal.ZERO;
            for (CartItem ci : entry.getValue()) {
                Product p = ci.getProduct();
                BigDecimal qty = ci.getQuantity();
                // Atomic check-and-decrement: returns 0 if not enough stock / not purchasable.
                int reserved = products.reserveStock(p.getId(), qty, today);
                if (reserved == 0) {
                    throw ApiException.conflict("Sorry, " + p.getName() + " is no longer available in the quantity "
                            + qty.stripTrailingZeros().toPlainString() + " " + p.getUnit().getLabel()
                            + ". Please update your cart.");
                }
                BigDecimal unitPrice = ProductService.effectivePrice(p.getPricePerUnit(), p.getDiscountPercent());
                BigDecimal line = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
                OrderItem item = new OrderItem();
                item.setOrder(order);
                item.setProduct(p);
                item.setProductName(p.getName());
                item.setUnit(p.getUnit());
                item.setQuantity(qty);
                item.setUnitPrice(unitPrice);
                item.setLineTotal(line);
                order.getItems().add(item);
                total = total.add(line);
            }
            order.setTotalAmount(total);

            Payment payment = new Payment();
            payment.setOrder(order);
            payment.setMethod(PaymentMethod.COD);
            payment.setStatus(PaymentStatus.PENDING);
            payment.setAmount(total);
            order.setPayment(payment);

            Order saved = orders.save(order);
            record(saved, null, OrderStatus.PENDING, buyer, "Order placed");
            notifications.notify(farmer.getId(),
                    "New order " + saved.getOrderNumber() + " received (Rs. " + total + ").", "/farmer/orders.html");
            created.add(saved);
        }
        cart.getItems().clear();
        return created.stream().map(o -> toDto(o, Viewer.BUYER)).toList();
    }

    private String newOrderNumber() {
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        for (int i = 0; i < 10; i++) {
            String candidate = "FS-" + day + "-" + String.format("%06d", RANDOM.nextInt(1_000_000));
            if (!orders.existsByOrderNumber(candidate)) {
                return candidate;
            }
        }
        throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                "Could not create an order number. Please try again.");
    }

    // =========================================================================== reads

    @Transactional(readOnly = true)
    public List<OrderDto> listForBuyer(Long buyerId) {
        return orders.findByBuyerIdOrderByCreatedAtDesc(buyerId).stream().map(o -> toDto(o, Viewer.BUYER)).toList();
    }

    @Transactional(readOnly = true)
    public OrderDto getForBuyer(Long buyerId, Long orderId) {
        return toDto(orders.findByIdAndBuyerId(orderId, buyerId)
                .orElseThrow(() -> ApiException.notFound("Order not found.")), Viewer.BUYER);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> listForFarmer(Long farmerId) {
        return orders.findByFarmerIdOrderByCreatedAtDesc(farmerId).stream().map(o -> toDto(o, Viewer.FARMER)).toList();
    }

    @Transactional(readOnly = true)
    public OrderDto getForFarmer(Long farmerId, Long orderId) {
        return toDto(orders.findByIdAndFarmerId(orderId, farmerId)
                .orElseThrow(() -> ApiException.notFound("Order not found.")), Viewer.FARMER);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> listForAdmin(String status) {
        List<Order> list = status == null || status.isBlank()
                ? orders.findAllByOrderByCreatedAtDesc()
                : orders.findByStatusOrderByCreatedAtDesc(parseStatus(status));
        return list.stream().map(o -> toDto(o, Viewer.ADMIN)).toList();
    }

    private static OrderStatus parseStatus(String s) {
        try {
            return OrderStatus.valueOf(s.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown order status: " + s);
        }
    }

    // =========================================================================== farmer actions

    @Transactional
    public OrderDto updateStatus(Long farmerId, Long orderId, OrderStatus target, String note) {
        Order o = orders.findByIdAndFarmerId(orderId, farmerId)
                .orElseThrow(() -> ApiException.notFound("Order not found."));
        if (o.isCancelRequested()) {
            throw ApiException.conflict("The buyer has asked to cancel this order. Approve or decline that request first.");
        }
        if (!allowedNext(o).contains(target)) {
            throw ApiException.conflict("An order that is " + label(o.getStatus())
                    + " cannot be moved to " + label(target) + ".");
        }
        OrderStatus from = o.getStatus();
        User farmer = o.getFarmer();

        if (target == OrderStatus.REJECTED) {
            restoreStock(o);
            o.setCancelReason(AuthService.blankToNull(note) != null ? note.trim() : "Rejected by the farmer");
        }
        o.setStatus(target);
        orders.save(o);
        record(o, from, target, farmer, AuthService.blankToNull(note));
        notifications.notify(o.getBuyer().getId(), "Order " + o.getOrderNumber() + " is now " + label(target) + ".",
                "/buyer/order-tracking.html?id=" + o.getId());
        return toDto(o, Viewer.FARMER);
    }

    /** Statuses the farmer may move this order to (ignoring any pending cancel request). */
    static List<OrderStatus> allowedNext(Order o) {
        boolean pickup = o.getDeliveryType() == DeliveryType.BUYER_PICKUP;
        return switch (o.getStatus()) {
            case PENDING -> List.of(OrderStatus.ACCEPTED, OrderStatus.REJECTED);
            case ACCEPTED -> List.of(OrderStatus.PROCESSING);
            case PROCESSING -> List.of(pickup ? OrderStatus.READY_FOR_PICKUP : OrderStatus.OUT_FOR_DELIVERY);
            case READY_FOR_PICKUP, OUT_FOR_DELIVERY -> List.of(OrderStatus.DELIVERED);
            default -> List.of();
        };
    }

    @Transactional
    public OrderDto markPaid(Long farmerId, Long orderId) {
        Order o = orders.findByIdAndFarmerId(orderId, farmerId)
                .orElseThrow(() -> ApiException.notFound("Order not found."));
        if (o.getStatus() != OrderStatus.DELIVERED) {
            throw ApiException.conflict("Payment can be marked as received only after the order is delivered.");
        }
        Payment pay = payments.findByOrderId(o.getId())
                .orElseThrow(() -> ApiException.notFound("Payment record not found."));
        if (pay.getStatus() == PaymentStatus.PAID) {
            throw ApiException.conflict("Payment is already marked as received.");
        }
        pay.setStatus(PaymentStatus.PAID);
        pay.setPaidAt(LocalDateTime.now());
        pay.setReceiptNumber("RC-" + o.getOrderNumber().substring(3));
        payments.save(pay);
        o.setPayment(pay);
        notifications.notify(o.getBuyer().getId(),
                "Payment of Rs. " + pay.getAmount() + " for order " + o.getOrderNumber() + " was recorded as received.",
                "/buyer/order-tracking.html?id=" + o.getId());
        return toDto(o, Viewer.FARMER);
    }

    /** Farmer answers a buyer's cancellation request made after the order was being prepared. */
    @Transactional
    public OrderDto decideCancellation(Long farmerId, Long orderId, boolean approve, String note) {
        Order o = orders.findByIdAndFarmerId(orderId, farmerId)
                .orElseThrow(() -> ApiException.notFound("Order not found."));
        if (!o.isCancelRequested()) {
            throw ApiException.conflict("There is no cancellation request on this order.");
        }
        OrderStatus from = o.getStatus();
        if (approve) {
            restoreStock(o);
            o.setStatus(OrderStatus.CANCELLED);
            o.setCancelRequested(false);
            o.setCancelReason(o.getCancelReason() == null ? "Cancelled by the buyer (approved by farmer)" : o.getCancelReason());
            orders.save(o);
            record(o, from, OrderStatus.CANCELLED, o.getFarmer(), "Cancellation approved. " + nz(note));
            notifications.notify(o.getBuyer().getId(), "Your cancellation request for order " + o.getOrderNumber()
                    + " was approved.", "/buyer/order-tracking.html?id=" + o.getId());
        } else {
            o.setCancelRequested(false);
            orders.save(o);
            record(o, from, from, o.getFarmer(), "Cancellation request declined. " + nz(note));
            notifications.notify(o.getBuyer().getId(), "Your cancellation request for order " + o.getOrderNumber()
                    + " was declined by the farmer.", "/buyer/order-tracking.html?id=" + o.getId());
        }
        return toDto(o, Viewer.FARMER);
    }

    // =========================================================================== buyer actions

    @Transactional
    public OrderDto cancelByBuyer(Long buyerId, Long orderId, String reason) {
        Order o = orders.findByIdAndBuyerId(orderId, buyerId)
                .orElseThrow(() -> ApiException.notFound("Order not found."));
        String why = AuthService.blankToNull(reason);
        OrderStatus from = o.getStatus();
        switch (from) {
            case PENDING, ACCEPTED -> {
                restoreStock(o);
                o.setStatus(OrderStatus.CANCELLED);
                o.setCancelReason(why == null ? "Cancelled by the buyer" : why);
                orders.save(o);
                record(o, from, OrderStatus.CANCELLED, o.getBuyer(), why == null ? "Cancelled by the buyer" : why);
                notifications.notify(o.getFarmer().getId(), "Order " + o.getOrderNumber() + " was cancelled by the buyer.",
                        "/farmer/order-details.html?id=" + o.getId());
            }
            case PROCESSING, READY_FOR_PICKUP, OUT_FOR_DELIVERY -> {
                if (o.isCancelRequested()) {
                    throw ApiException.conflict("You have already asked to cancel this order. Please wait for the farmer's reply.");
                }
                o.setCancelRequested(true);
                o.setCancelReason(why == null ? "Cancellation requested by the buyer" : why);
                orders.save(o);
                record(o, from, from, o.getBuyer(), "Cancellation requested: " + (why == null ? "no reason given" : why));
                notifications.notify(o.getFarmer().getId(), "The buyer asked to cancel order " + o.getOrderNumber()
                        + ". Please approve or decline.", "/farmer/order-details.html?id=" + o.getId());
            }
            default -> throw ApiException.conflict("An order that is " + label(from) + " can no longer be cancelled.");
        }
        return toDto(o, Viewer.BUYER);
    }

    // =========================================================================== helpers

    private void restoreStock(Order o) {
        for (OrderItem item : o.getItems()) {
            products.restoreStock(item.getProduct().getId(), item.getQuantity());
        }
    }

    private void record(Order o, OrderStatus from, OrderStatus to, User by, String note) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrder(o);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setChangedBy(by);
        h.setNote(note == null || note.isBlank() ? null : (note.length() > 500 ? note.substring(0, 500) : note.trim()));
        history.save(h);
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }

    static String label(OrderStatus s) {
        return s.name().toLowerCase().replace('_', ' ');
    }

    // =========================================================================== mapping

    OrderDto toDto(Order o, Viewer viewer) {
        boolean live = o.getStatus() != OrderStatus.REJECTED && o.getStatus() != OrderStatus.CANCELLED;
        // Contact details and street addresses are shared only once the farmer has accepted.
        boolean shared = live && o.getStatus() != OrderStatus.PENDING;
        boolean admin = viewer == Viewer.ADMIN;

        PartyDto buyer = new PartyDto(o.getBuyer().getId(), o.getBuyer().getFullName(),
                (shared && viewer == Viewer.FARMER) || admin ? o.getBuyer().getMobile() : null);
        PartyDto farmer = new PartyDto(o.getFarmer().getId(), o.getFarmer().getFullName(),
                (shared && viewer == Viewer.BUYER) || admin ? o.getFarmer().getMobile() : null);

        AddressDto delivery = null;
        if (o.getDeliveryAddress() != null) {
            delivery = Mappers.address(o.getDeliveryAddress(), (shared && viewer == Viewer.FARMER) || admin);
        }
        AddressDto pickup = null;
        if (o.getDeliveryType() == DeliveryType.BUYER_PICKUP && !o.getItems().isEmpty()) {
            Address farm = o.getItems().get(0).getProduct().getAddress();
            pickup = Mappers.address(farm, (shared && viewer == Viewer.BUYER) || viewer == Viewer.FARMER || admin);
        }

        List<OrderItemDto> items = new ArrayList<>();
        for (OrderItem i : o.getItems()) {
            String img = i.getProduct().getImagePath();
            items.add(new OrderItemDto(i.getId(), i.getProduct().getId(), i.getProductName(),
                    img == null ? null : "/uploads/" + img, i.getUnit().name(), i.getUnit().getLabel(),
                    i.getQuantity().stripTrailingZeros(), i.getUnitPrice(), i.getLineTotal(),
                    reviews.existsByOrderItemId(i.getId())));
        }
        Payment pay = o.getPayment();
        PaymentDto payment = pay == null ? null : new PaymentDto(pay.getMethod().name(), pay.getStatus().name(),
                pay.getAmount(), pay.getPaidAt(), pay.getReceiptNumber());
        List<HistoryDto> hist = history.findByOrderIdOrderByChangedAtAsc(o.getId()).stream()
                .map(h -> new HistoryDto(h.getFromStatus() == null ? null : h.getFromStatus().name(),
                        h.getToStatus().name(), h.getChangedBy().getFullName(), h.getNote(), h.getChangedAt()))
                .toList();

        List<String> farmerActions = new ArrayList<>();
        String buyerAction = null;
        if (viewer == Viewer.FARMER) {
            if (o.isCancelRequested()) {
                farmerActions.add("APPROVE_CANCEL");
                farmerActions.add("DECLINE_CANCEL");
            } else {
                allowedNext(o).forEach(s -> farmerActions.add(s.name()));
                if (o.getStatus() == OrderStatus.DELIVERED && pay != null && pay.getStatus() == PaymentStatus.PENDING) {
                    farmerActions.add("MARK_PAID");
                }
            }
        }
        if (viewer == Viewer.BUYER) {
            switch (o.getStatus()) {
                case PENDING, ACCEPTED -> buyerAction = "CANCEL";
                case PROCESSING, READY_FOR_PICKUP, OUT_FOR_DELIVERY -> buyerAction = o.isCancelRequested() ? null : "REQUEST_CANCEL";
                default -> buyerAction = null;
            }
        }
        return new OrderDto(o.getId(), o.getOrderNumber(), o.getStatus().name(), o.getDeliveryType().name(),
                o.getTotalAmount(), o.getBuyerNote(), o.getCancelReason(), o.isCancelRequested(),
                o.getCreatedAt(), o.getUpdatedAt(), buyer, farmer, delivery, pickup, items, payment, hist,
                farmerActions, buyerAction);
    }

    // =========================================================================== dashboard numbers

    @Transactional(readOnly = true)
    public FarmerStats farmerStats(Long farmerId) {
        List<Order> mine = orders.findByFarmerIdOrderByCreatedAtDesc(farmerId);
        long pending = 0, active = 0, delivered = 0;
        BigDecimal sales = BigDecimal.ZERO, received = BigDecimal.ZERO;
        for (Order o : mine) {
            switch (o.getStatus()) {
                case PENDING -> pending++;
                case ACCEPTED, PROCESSING, READY_FOR_PICKUP, OUT_FOR_DELIVERY -> active++;
                case DELIVERED -> {
                    delivered++;
                    sales = sales.add(o.getTotalAmount());
                    if (o.getPayment() != null && o.getPayment().getStatus() == PaymentStatus.PAID) {
                        received = received.add(o.getPayment().getAmount());
                    }
                }
                default -> { }
            }
        }
        LocalDate today = LocalDate.now();
        List<Product> prods = products.findByFarmerIdOrderByCreatedAtDesc(farmerId);
        long live = prods.stream().filter(p -> "AVAILABLE".equals(ProductService.displayStatus(p, today))).count();
        long soon = prods.stream().filter(p -> "AVAILABLE".equals(ProductService.displayStatus(p, today)))
                .filter(p -> {
                    Freshness.Level l = Freshness.level(p.getHarvestDate(), p.getExpiryDate(), today);
                    return l == Freshness.Level.APPROACHING || l == Freshness.Level.PRIORITY_SALE;
                }).count();
        return new FarmerStats(pending, active, delivered, sales, received, prods.size(), live, soon);
    }

    @Transactional(readOnly = true)
    public BuyerStats buyerStats(Long buyerId, int cartItems) {
        List<Order> mine = orders.findByBuyerIdOrderByCreatedAtDesc(buyerId);
        long active = 0, delivered = 0;
        BigDecimal spent = BigDecimal.ZERO;
        for (Order o : mine) {
            switch (o.getStatus()) {
                case PENDING, ACCEPTED, PROCESSING, READY_FOR_PICKUP, OUT_FOR_DELIVERY -> active++;
                case DELIVERED -> {
                    delivered++;
                    spent = spent.add(o.getTotalAmount());
                }
                default -> { }
            }
        }
        return new BuyerStats(active, mine.size(), delivered, spent, cartItems);
    }
}
