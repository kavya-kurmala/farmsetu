package com.farmsetu.service;

import com.farmsetu.dto.ReviewDtos.ReviewDto;
import com.farmsetu.dto.ReviewDtos.ReviewRequest;
import com.farmsetu.entity.*;
import com.farmsetu.entity.enums.OrderStatus;
import com.farmsetu.exception.ApiException;
import com.farmsetu.repository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class ReviewService {

    private final ReviewRepository reviews;
    private final OrderItemRepository orderItems;
    private final ProductRepository products;
    private final FarmerProfileRepository farmerProfiles;
    private final NotificationService notifications;

    public ReviewService(ReviewRepository reviews, OrderItemRepository orderItems, ProductRepository products,
                         FarmerProfileRepository farmerProfiles, NotificationService notifications) {
        this.reviews = reviews;
        this.orderItems = orderItems;
        this.products = products;
        this.farmerProfiles = farmerProfiles;
        this.notifications = notifications;
    }

    /** A buyer may review an item once, and only after the order has been delivered. */
    @Transactional
    public ReviewDto create(Long buyerId, ReviewRequest req) {
        OrderItem item = orderItems.findById(req.orderItemId())
                .orElseThrow(() -> ApiException.notFound("Purchased item not found."));
        Order order = item.getOrder();
        if (!order.getBuyer().getId().equals(buyerId)) {
            // same message as "not found" so other people's order items cannot be probed
            throw ApiException.notFound("Purchased item not found.");
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw ApiException.conflict("You can review a product only after the order has been delivered.");
        }
        if (reviews.existsByOrderItemId(item.getId())) {
            throw ApiException.conflict("You have already reviewed this purchase.");
        }
        Review r = new Review();
        r.setOrderItem(item);
        r.setBuyer(order.getBuyer());
        r.setFarmer(order.getFarmer());
        r.setProduct(item.getProduct());
        r.setRating(req.rating());
        r.setComment(AuthService.blankToNull(req.comment()));
        try {
            reviews.saveAndFlush(r);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("You have already reviewed this purchase.");
        }
        recalculate(order.getFarmer().getId(), item.getProduct().getId());
        notifications.notify(order.getFarmer().getId(),
                "You received a " + req.rating() + "-star review for " + item.getProductName() + ".",
                "/farmer/profile.html");
        return toDto(r);
    }

    /** Refreshes the stored average rating of a farmer and a product from the reviews table. */
    @Transactional
    public void recalculate(Long farmerId, Long productId) {
        Double farmerAvg = reviews.averageRatingForFarmer(farmerId);
        long farmerCount = reviews.countByFarmerId(farmerId);
        farmerProfiles.findByUserId(farmerId).ifPresent(fp -> {
            fp.setRatingAverage(round(farmerAvg));
            fp.setRatingCount((int) farmerCount);
        });
        Double productAvg = reviews.averageRatingForProduct(productId);
        long productCount = reviews.countByProductId(productId);
        products.findById(productId).ifPresent(p -> {
            p.setRatingAverage(round(productAvg));
            p.setRatingCount((int) productCount);
        });
    }

    private static BigDecimal round(Double avg) {
        return avg == null ? BigDecimal.ZERO.setScale(2) : BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> forFarmer(Long farmerId) {
        return reviews.findByFarmerIdOrderByCreatedAtDesc(farmerId).stream().map(ReviewService::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> forProduct(Long productId) {
        return reviews.findByProductIdOrderByCreatedAtDesc(productId).stream().map(ReviewService::toDto).toList();
    }

    /** Only the buyer's first name is shown publicly. */
    static ReviewDto toDto(Review r) {
        String full = r.getBuyer().getFullName();
        String first = full.contains(" ") ? full.substring(0, full.indexOf(' ')) : full;
        return new ReviewDto(r.getId(), r.getRating(), r.getComment(), first, r.getProduct().getId(),
                r.getProduct().getName(), r.getCreatedAt());
    }
}
