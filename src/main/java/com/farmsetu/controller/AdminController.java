package com.farmsetu.controller;

import com.farmsetu.dto.AdminDtos.*;
import com.farmsetu.dto.CommonDtos.MessageResponse;
import com.farmsetu.dto.OrderDtos.OrderDto;
import com.farmsetu.dto.ProductDtos.ProductDto;
import com.farmsetu.entity.enums.Role;
import com.farmsetu.exception.ApiException;
import com.farmsetu.security.CustomUserDetails;
import com.farmsetu.service.AdminService;
import com.farmsetu.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Everything under /api/admin/** (restricted to the ADMIN role in SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService admin;
    private final OrderService orders;

    public AdminController(AdminService admin, OrderService orders) {
        this.admin = admin;
        this.orders = orders;
    }

    @GetMapping("/stats")
    public AdminStats stats() {
        return admin.stats();
    }

    @GetMapping("/users")
    public List<AdminUserDto> users(@RequestParam String role) {
        try {
            return admin.listUsers(Role.valueOf(role.trim().toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Role must be FARMER or BUYER.");
        }
    }

    @PatchMapping("/users/{id}/status")
    public MessageResponse userStatus(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                                      @Valid @RequestBody UserStatusRequest req) {
        admin.setUserStatus(me.getId(), id, req.status());
        return new MessageResponse("User status updated.");
    }

    @GetMapping("/products")
    public List<ProductDto> products() {
        return admin.listProducts();
    }

    @PatchMapping("/products/{id}/status")
    public MessageResponse productStatus(@PathVariable Long id, @Valid @RequestBody ProductStatusRequest req) {
        admin.setProductStatus(id, req.status());
        return new MessageResponse("Product status updated.");
    }

    @GetMapping("/orders")
    public List<OrderDto> orders(@RequestParam(required = false) String status) {
        return orders.listForAdmin(status);
    }

    @GetMapping("/reports")
    public List<ReportDto> reports(@RequestParam(required = false) String status) {
        try {
            return admin.listReports(status);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Unknown report status.");
        }
    }

    @PostMapping("/reports/{id}/resolve")
    public MessageResponse resolve(@AuthenticationPrincipal CustomUserDetails me, @PathVariable Long id,
                                   @Valid @RequestBody ReportResolveRequest req) {
        admin.resolveReport(me.getId(), id, req);
        return new MessageResponse("Report updated.");
    }

    @GetMapping("/messages")
    public List<ContactMessageDto> messages() {
        return admin.contactMessages();
    }
}
