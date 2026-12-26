package com.farmsetu.controller;

import com.farmsetu.dto.CommonDtos.MessageResponse;
import com.farmsetu.dto.OrderDtos.*;
import com.farmsetu.dto.ProductDtos.*;
import com.farmsetu.security.CustomUserDetails;
import com.farmsetu.service.OrderService;
import com.farmsetu.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Everything under /api/farmer/** (restricted to the FARMER role in SecurityConfig). */
@RestController
@RequestMapping("/api/farmer")
public class FarmerController {

    private final ProductService products;
    private final OrderService orders;

    public FarmerController(ProductService products, OrderService orders) {
        this.products = products;
        this.orders = orders;
    }

    @GetMapping("/stats")
    public FarmerStats stats(@AuthenticationPrincipal CustomUserDetails me) {
        return orders.farmerStats(me.getId());
    }

    // ------------------------------------------------------------------ products

    @GetMapping("/products")
    public List<ProductDto> myProducts(@AuthenticationPrincipal CustomUserDetails me) {
        return products.listForFarmer(me.getId());
    }

    @GetMapping("/products/{id}")
    public ProductDto myProduct(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id) {
        return products.getForFarmer(me.getId(), id);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDto create(@AuthenticationPrincipal CustomUserDetails me, @Valid @RequestBody ProductRequest req) {
        return products.create(me.getId(), req);
    }

    @PutMapping("/products/{id}")
    public ProductDto update(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                             @Valid @RequestBody ProductRequest req) {
        return products.update(me.getId(), id, req);
    }

    @PostMapping(value = "/products/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProductDto uploadImage(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                                  @RequestParam("file") MultipartFile file) {
        return products.uploadImage(me.getId(), id, file);
    }

    @PatchMapping("/products/{id}/availability")
    public ProductDto availability(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                                   @Valid @RequestBody AvailabilityRequest req) {
        return products.setAvailability(me.getId(), id, req.available());
    }

    @PatchMapping("/products/{id}/discount")
    public ProductDto discount(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                               @Valid @RequestBody DiscountRequest req) {
        return products.setDiscount(me.getId(), id, req.discountPercent());
    }

    @DeleteMapping("/products/{id}")
    public MessageResponse delete(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id) {
        products.delete(me.getId(), id);
        return new MessageResponse("Product deleted.");
    }

    // ------------------------------------------------------------------ orders

    @GetMapping("/orders")
    public List<OrderDto> orders(@AuthenticationPrincipal CustomUserDetails me) {
        return orders.listForFarmer(me.getId());
    }

    @GetMapping("/orders/{id}")
    public OrderDto order(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id) {
        return orders.getForFarmer(me.getId(), id);
    }

    @PostMapping("/orders/{id}/status")
    public OrderDto updateStatus(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                                 @Valid @RequestBody StatusUpdateRequest req) {
        return orders.updateStatus(me.getId(), id, req.status(), req.note());
    }

    @PostMapping("/orders/{id}/payment-received")
    public OrderDto markPaid(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id) {
        return orders.markPaid(me.getId(), id);
    }

    @PostMapping("/orders/{id}/cancellation")
    public OrderDto decideCancellation(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                                       @Valid @RequestBody CancellationDecisionRequest req) {
        return orders.decideCancellation(me.getId(), id, req.approve(), req.note());
    }
}
