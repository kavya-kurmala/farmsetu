package com.farmsetu.service;

import java.math.BigDecimal;

public final class GeoUtil {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private GeoUtil() {
    }

    /**
     * Great-circle ("as the crow flies") distance in km, or null when either side has no
     * coordinates. It is NOT a road distance, so the UI labels it "approx.".
     */
    public static Double distanceKm(BigDecimal lat1, BigDecimal lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) {
            return null;
        }
        double p1 = Math.toRadians(lat1.doubleValue());
        double p2 = Math.toRadians(lat2);
        double dLat = p2 - p1;
        double dLon = Math.toRadians(lon2 - lon1.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(p1) * Math.cos(p2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double km = 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
        return Math.round(km * 10.0) / 10.0;
    }
}
