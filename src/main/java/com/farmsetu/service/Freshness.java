package com.farmsetu.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Freshness rules. Shelf life differs per crop, so the level is based on THIS batch's own
 * harvest and expiry dates rather than a fixed number of days.
 *
 *  EXPIRED        - expiry date has passed
 *  PRIORITY_SALE  - 1 day or less left: should be sold immediately
 *  APPROACHING    - 2 days or less left, or the last 25 % of its shelf life
 *  FRESH          - everything else
 *
 * These are advisory estimates and do not replace a real quality inspection.
 */
public final class Freshness {

    public enum Level { FRESH, APPROACHING, PRIORITY_SALE, EXPIRED }

    private Freshness() {
    }

    public static long daysLeft(LocalDate expiry, LocalDate today) {
        return ChronoUnit.DAYS.between(today, expiry);
    }

    public static Level level(LocalDate harvest, LocalDate expiry, LocalDate today) {
        long left = daysLeft(expiry, today);
        if (left < 0) {
            return Level.EXPIRED;
        }
        if (left <= 1) {
            return Level.PRIORITY_SALE;
        }
        long total = ChronoUnit.DAYS.between(harvest, expiry);
        double fractionLeft = total > 0 ? (double) left / total : 0.0;
        if (left <= 2 || fractionLeft <= 0.25) {
            return Level.APPROACHING;
        }
        return Level.FRESH;
    }
}
