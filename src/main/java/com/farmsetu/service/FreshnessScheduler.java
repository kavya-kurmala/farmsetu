package com.farmsetu.service;

import com.farmsetu.entity.Product;
import com.farmsetu.entity.enums.ProductStatus;
import com.farmsetu.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.List;

/**
 * Daily freshness job (and once at start-up):
 *  1. listings past their expiry date are marked EXPIRED - kept in the farmer's records, never deleted;
 *  2. farmers are notified about listings that must be sold today or tomorrow.
 *
 * A TransactionTemplate is used (instead of @Transactional) because these methods call each
 * other on "this", which would bypass Spring's transaction proxy.
 */
@Component
public class FreshnessScheduler {

    private static final Logger log = LoggerFactory.getLogger(FreshnessScheduler.class);

    private final ProductRepository products;
    private final NotificationService notifications;
    private final TransactionTemplate tx;

    public FreshnessScheduler(ProductRepository products, NotificationService notifications, TransactionTemplate tx) {
        this.products = products;
        this.notifications = notifications;
        this.tx = tx;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        expireOldListings();
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Kolkata")
    public void daily() {
        expireOldListings();
        warnAboutPrioritySales();
    }

    public void expireOldListings() {
        tx.executeWithoutResult(status -> {
            List<Product> expired = products.findByStatusAndExpiryDateBefore(ProductStatus.AVAILABLE, LocalDate.now());
            for (Product p : expired) {
                p.setStatus(ProductStatus.EXPIRED);
                notifications.notify(p.getFarmer().getId(),
                        "\"" + p.getName() + "\" has passed its expiry date and was taken off sale.",
                        "/farmer/products.html");
            }
            if (!expired.isEmpty()) {
                log.info("Marked {} listing(s) as expired", expired.size());
            }
        });
    }

    public void warnAboutPrioritySales() {
        tx.executeWithoutResult(status -> {
            LocalDate today = LocalDate.now();
            for (Product p : products.findAll()) {
                if (p.getStatus() != ProductStatus.AVAILABLE || p.getAvailableQuantity().signum() <= 0) {
                    continue;
                }
                long left = Freshness.daysLeft(p.getExpiryDate(), today);
                if (left == 0 || left == 1) {
                    notifications.notify(p.getFarmer().getId(),
                            "\"" + p.getName() + "\" expires " + (left == 0 ? "today" : "tomorrow")
                                    + ". Consider a discount to sell it quickly.", "/farmer/products.html");
                }
            }
        });
    }
}
