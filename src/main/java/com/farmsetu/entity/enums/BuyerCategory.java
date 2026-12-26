package com.farmsetu.entity.enums;

public enum BuyerCategory {
    INDIVIDUAL("Individual / Household"),
    RETAILER("Retail Shop Owner"),
    HOTEL_RESTAURANT("Hotel / Restaurant"),
    WHOLESALER("Wholesaler");

    private final String label;

    BuyerCategory(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
