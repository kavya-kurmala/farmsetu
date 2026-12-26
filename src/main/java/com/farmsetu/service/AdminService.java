package com.farmsetu.service;

import com.farmsetu.dto.AdminDtos.*;
import com.farmsetu.dto.ProductDtos.ProductDto;
import com.farmsetu.entity.*;
import com.farmsetu.entity.enums.*;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
public class AdminService {

    private final UserRepository users;
    private final FarmerProfileRepository farmerProfiles;
    private final BuyerProfileRepository buyerProfiles;
    private final AddressRepository addresses;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final ReportRepository reports;
    private final ReviewRepository reviews;
    private final ContactMessageRepository contacts;
    private final ProductService productService;
    private final ReviewService reviewService;
    private final NotificationService notifications;

    public AdminService(UserRepository users, FarmerProfileRepository farmerProfiles,
                        BuyerProfileRepository buyerProfiles, AddressRepository addresses,
                        ProductRepository products, OrderRepository orders, PaymentRepository payments,
                        ReportRepository reports, ReviewRepository reviews, ContactMessageRepository contacts,
                        ProductService productService, ReviewService reviewService,
                        NotificationService notifications) {
        this.users = users;
        this.farmerProfiles = farmerProfiles;
        this.buyerProfiles = buyerProfiles;
        this.addresses = addresses;
        this.products = products;
        this.orders = orders;
        this.payments = payments;
        this.reports = reports;
        this.reviews = reviews;
        this.contacts = contacts;
        this.productService = productService;
        this.reviewService = reviewService;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public AdminStats stats() {
        long farmers = users.findByRoleOrderByCreatedAtDesc(Role.FARMER).size();
        long buyers = users.findByRoleOrderByCreatedAtDesc(Role.BUYER).size();
        BigDecimal sales = orders.findByStatusOrderByCreatedAtDesc(OrderStatus.DELIVERED).stream()
                .map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new AdminStats(farmers, buyers, products.count(), products.countByStatus(ProductStatus.AVAILABLE),
                orders.count(), orders.countByStatus(OrderStatus.PENDING), orders.countByStatus(OrderStatus.DELIVERED),
                orders.countByStatus(OrderStatus.CANCELLED), sales, payments.totalByStatus(PaymentStatus.PAID),
                reports.countByStatus(ReportStatus.OPEN));
    }

    // ------------------------------------------------------------------ users

    @Transactional(readOnly = true)
    public List<AdminUserDto> listUsers(Role role) {
        if (role == Role.ADMIN) {
            throw ApiException.badRequest("Choose FARMER or BUYER.");
        }
        List<AdminUserDto> out = new ArrayList<>();
        for (User u : users.findByRoleOrderByCreatedAtDesc(role)) {
            Address home = addresses.findByUserId(u.getId()).stream()
                    .sorted((a, b) -> Boolean.compare(b.isDefaultAddress(), a.isDefaultAddress()))
                    .findFirst().orElse(null);
            String location = home == null ? null : home.getDistrict() + ", " + home.getState();
            String farmName = null;
            String category = null;
            String business = null;
            BigDecimal rating = null;
            long productCount = 0;
            long orderCount;
            if (role == Role.FARMER) {
                FarmerProfile fp = farmerProfiles.findByUserId(u.getId()).orElse(null);
                farmName = fp == null ? null : fp.getFarmName();
                rating = fp == null ? null : fp.getRatingAverage();
                productCount = products.countByFarmerId(u.getId());
                orderCount = orders.countByFarmerId(u.getId());
            } else {
                BuyerProfile bp = buyerProfiles.findByUserId(u.getId()).orElse(null);
                category = bp == null ? null : bp.getBuyerCategory().getLabel();
                business = bp == null ? null : bp.getBusinessName();
                orderCount = orders.countByBuyerId(u.getId());
            }
            long cancelled = role == Role.BUYER ? orders.countByBuyerIdAndStatus(u.getId(), OrderStatus.CANCELLED) : 0;
            out.add(new AdminUserDto(u.getId(), u.getFullName(), u.getMobile(), u.getEmail(), u.getRole().name(),
                    u.getStatus().name(), u.getCreatedAt(), location, farmName, category, business, productCount,
                    orderCount, cancelled, rating));
        }
        return out;
    }

    @Transactional
    public void setUserStatus(Long adminId, Long userId, UserStatus status) {
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User not found."));
        if (u.getRole() == Role.ADMIN) {
            throw ApiException.forbidden("Administrator accounts cannot be blocked here.");
        }
        if (u.getId().equals(adminId)) {
            throw ApiException.forbidden("You cannot block yourself.");
        }
        u.setStatus(status);
        notifications.notify(u.getId(), status == UserStatus.BLOCKED
                ? "Your account has been blocked by an administrator."
                : "Your account has been re-activated.", "/index.html");
    }

    // ------------------------------------------------------------------ products

    @Transactional(readOnly = true)
    public List<ProductDto> listProducts() {
        LocalDate today = LocalDate.now();
        List<Product> all = products.findAll();
        all.sort(Comparator.comparing(Product::getId).reversed());
        Map<Long, FarmerProfile> profiles = new HashMap<>();
        for (Product p : all) {
            Long fid = p.getFarmer().getId();
            if (!profiles.containsKey(fid)) {
                farmerProfiles.findByUserId(fid).ifPresent(fp -> profiles.put(fid, fp));
            }
        }
        return all.stream().map(p -> productService.toDto(p, null, true, profiles, today)).toList();
    }

    @Transactional
    public void setProductStatus(Long productId, ProductStatus status) {
        Product p = products.findById(productId).orElseThrow(() -> ApiException.notFound("Product not found."));
        if (status == ProductStatus.AVAILABLE && p.getExpiryDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("This listing has expired; the farmer must update the expiry date.");
        }
        if (status == ProductStatus.SOLD_OUT || status == ProductStatus.EXPIRED) {
            throw ApiException.badRequest("Choose AVAILABLE, UNAVAILABLE or REMOVED.");
        }
        p.setStatus(status);
        if (status == ProductStatus.REMOVED) {
            notifications.notify(p.getFarmer().getId(),
                    "Your listing \"" + p.getName() + "\" was removed by an administrator.", "/farmer/products.html");
        }
    }

    // ------------------------------------------------------------------ reports

    @Transactional(readOnly = true)
    public List<ReportDto> listReports(String status) {
        List<Report> list = status == null || status.isBlank()
                ? reports.findAllByOrderByCreatedAtDesc()
                : reports.findByStatusOrderByCreatedAtDesc(ReportStatus.valueOf(status.trim().toUpperCase()));
        return list.stream().map(this::toDto).toList();
    }

    private ReportDto toDto(Report r) {
        String label = switch (r.getTargetType()) {
            case PRODUCT -> products.findById(r.getTargetId()).map(p -> p.getName() + " (by " + p.getFarmer().getFullName() + ")")
                    .orElse("(deleted product)");
            case USER -> users.findById(r.getTargetId()).map(u -> u.getFullName() + " (" + u.getRole() + ")")
                    .orElse("(deleted user)");
            case REVIEW -> reviews.findById(r.getTargetId()).map(v -> "\"" + (v.getComment() == null ? "" : v.getComment())
                    + "\" - " + v.getRating() + " stars").orElse("(deleted review)");
        };
        return new ReportDto(r.getId(), r.getReporter().getFullName(), r.getTargetType(), r.getTargetId(), label,
                r.getReason(), r.getStatus(), r.getResolutionNote(), r.getCreatedAt());
    }

    /** Resolves or dismisses a report; "removeTarget" hides the product, blocks the user or deletes the review. */
    @Transactional
    public void resolveReport(Long adminId, Long reportId, ReportResolveRequest req) {
        Report r = reports.findById(reportId).orElseThrow(() -> ApiException.notFound("Report not found."));
        if (r.getStatus() != ReportStatus.OPEN) {
            throw ApiException.conflict("This report was already handled.");
        }
        if (req.status() == ReportStatus.OPEN) {
            throw ApiException.badRequest("Choose RESOLVED or DISMISSED.");
        }
        if (req.status() == ReportStatus.RESOLVED && Boolean.TRUE.equals(req.removeTarget())) {
            switch (r.getTargetType()) {
                case PRODUCT -> products.findById(r.getTargetId()).ifPresent(p -> p.setStatus(ProductStatus.REMOVED));
                case USER -> users.findById(r.getTargetId()).ifPresent(u -> {
                    if (u.getRole() == Role.ADMIN || u.getId().equals(adminId)) {
                        throw ApiException.forbidden("This account cannot be blocked.");
                    }
                    u.setStatus(UserStatus.BLOCKED);
                });
                case REVIEW -> reviews.findById(r.getTargetId()).ifPresent(v -> {
                    Long farmerId = v.getFarmer().getId();
                    Long productId = v.getProduct().getId();
                    reviews.delete(v);
                    reviews.flush();
                    reviewService.recalculate(farmerId, productId);
                });
            }
        }
        r.setStatus(req.status());
        r.setResolutionNote(AuthService.blankToNull(req.note()));
    }

    // ------------------------------------------------------------------ contact messages

    @Transactional(readOnly = true)
    public List<ContactMessageDto> contactMessages() {
        return contacts.findTop100ByOrderByCreatedAtDesc().stream()
                .map(m -> new ContactMessageDto(m.getId(), m.getName(), m.getEmail(), m.getMessage(), m.getCreatedAt()))
                .toList();
    }
}
