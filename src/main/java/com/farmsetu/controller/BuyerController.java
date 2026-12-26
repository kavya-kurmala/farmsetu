package com.farmsetu.controller;

import com.farmsetu.dto.CartDtos.*;
import com.farmsetu.dto.OrderDtos.*;
import com.farmsetu.dto.ReviewDtos.ReviewDto;
import com.farmsetu.dto.ReviewDtos.ReviewRequest;
import com.farmsetu.security.CustomUserDetails;
import com.farmsetu.service.CartService;
import com.farmsetu.service.OrderService;
import com.farmsetu.service.ReviewService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Cart, orders and reviews (restricted to the BUYER role in SecurityConfig). */
@RestController
@RequestMapping("/api")
public class BuyerController {

    private final CartService cart;
    private final OrderService orders;
    private final ReviewService reviews;

    public BuyerController(CartService cart, OrderService orders, ReviewService reviews) {
        this.cart = cart;
        this.orders = orders;
        this.reviews = reviews;
    }

    // ------------------------------------------------------------------ cart

    @GetMapping("/cart")
    public CartDto getCart(@AuthenticationPrincipal CustomUserDetails me) {
        return cart.get(me.getId());
    }

    @PostMapping("/cart/items")
    public CartDto addToCart(@AuthenticationPrincipal CustomUserDetails me, @Valid @RequestBody CartAddRequest req) {
        return cart.add(me.getId(), req);
    }

    @PutMapping("/cart/items/{itemId}")
    public CartDto updateCartItem(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long itemId,
                                  @Valid @RequestBody CartUpdateRequest req) {
        return cart.update(me.getId(), itemId, req.quantity());
    }

    @DeleteMapping("/cart/items/{itemId}")
    public CartDto removeCartItem(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long itemId) {
        return cart.remove(me.getId(), itemId);
    }

    // ------------------------------------------------------------------ orders

    @PostMapping("/orders/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    public List<OrderDto> checkout(@AuthenticationPrincipal CustomUserDetails me, @Valid @RequestBody CheckoutRequest req) {
        return orders.checkout(me.getId(), req);
    }

    @GetMapping("/orders")
    public List<OrderDto> myOrders(@AuthenticationPrincipal CustomUserDetails me) {
        return orders.listForBuyer(me.getId());
    }

    @GetMapping("/orders/stats")
    public BuyerStats stats(@AuthenticationPrincipal CustomUserDetails me) {
        return orders.buyerStats(me.getId(), cart.get(me.getId()).items().size());
    }

    @GetMapping("/orders/{id}")
    public OrderDto myOrder(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id) {
        return orders.getForBuyer(me.getId(), id);
    }

    @PostMapping("/orders/{id}/cancel")
    public OrderDto cancel(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                           @Valid @RequestBody(required = false) CancelRequest req) {
        return orders.cancelByBuyer(me.getId(), id, req == null ? null : req.reason());
    }

    // ------------------------------------------------------------------ reviews

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewDto review(@AuthenticationPrincipal CustomUserDetails me, @Valid @RequestBody ReviewRequest req) {
        return reviews.create(me.getId(), req);
    }
}
