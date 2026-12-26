package com.farmsetu.entity.enums;

/**
 * AVAILABLE   - visible and purchasable (while stock > 0 and not expired)
 * UNAVAILABLE - farmer switched the listing off manually
 * SOLD_OUT    - stock reached zero
 * EXPIRED     - expiry date passed (set by the freshness scheduler, kept for the farmer's records)
 * REMOVED     - hidden by admin (e.g. after a report)
 */
public enum ProductStatus {
    AVAILABLE,
    UNAVAILABLE,
    SOLD_OUT,
    EXPIRED,
    REMOVED
}
